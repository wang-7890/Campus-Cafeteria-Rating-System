package com.spring.restaurantdishes.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spring.restaurantdishes.exception.AiServiceException;
import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.WarningQueryDTO;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.ai.*;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class IssueWarningService {
    public static final String ADVICE_PROMPT_VERSION = "warning-advice-v1";
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final ChatModel chatModel;
    private final AiRateLimiter rateLimiter;
    private final String modelName;
    private final int minNegative;
    private final int minReviews;
    private final int minUsers;
    private final double minRate;
    private final double minIncrease;

    public IssueWarningService(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper, ChatModel chatModel,
            AiRateLimiter rateLimiter, @Value("${langchain4j.open-ai.chat-model.model-name:unknown}") String modelName,
            @Value("${app.ai.warning.min-negative:3}") int minNegative,
            @Value("${app.ai.warning.min-reviews:5}") int minReviews,
            @Value("${app.ai.warning.min-users:2}") int minUsers,
            @Value("${app.ai.warning.min-rate:0.2}") double minRate,
            @Value("${app.ai.warning.min-increase:0.1}") double minIncrease) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        this.chatModel = chatModel;
        this.rateLimiter = rateLimiter;
        this.modelName = modelName;
        this.minNegative = minNegative;
        this.minReviews = minReviews;
        this.minUsers = minUsers;
        this.minRate = minRate;
        this.minIncrease = minIncrease;
    }

    /** 只刷新受影响菜品的菜品、窗口、食堂三个范围，避免每条评价都全表扫描。 */
    public void refreshForReview(Long reviewId) {
        List<Long> dishIds = jdbcTemplate.queryForList("SELECT dish_id FROM review WHERE id=?", Long.class, reviewId);
        if (!dishIds.isEmpty()) refreshForDish(dishIds.get(0));
    }

    /** 删除评价后原行已不存在，按此前保存的菜品 ID 刷新三个统计范围。 */
    public void refreshForDish(Long dishId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id AS dish_id,window_id,canteen_id FROM dish WHERE id=?", dishId);
        if (rows.isEmpty()) return;
        Map<String, Object> row = rows.get(0);
        for (String dimension : ReviewAspectParser.DIMENSIONS) {
            refresh(new Scope("DISH", ((Number) row.get("dish_id")).longValue()), dimension);
            if (row.get("window_id") != null) refresh(new Scope("WINDOW", ((Number) row.get("window_id")).longValue()), dimension);
            if (row.get("canteen_id") != null) refresh(new Scope("CANTEEN", ((Number) row.get("canteen_id")).longValue()), dimension);
        }
    }

    @Scheduled(initialDelayString = "${app.ai.warning.initial-delay-ms:30000}",
            fixedDelayString = "${app.ai.warning.refresh-delay-ms:300000}")
    public void refreshAll() {
        LocalDateTime start = LocalDateTime.now().minusDays(35);
        List<Scope> scopes = new ArrayList<>();
        scopes.addAll(jdbcTemplate.query("SELECT DISTINCT 'DISH',d.id FROM dish d JOIN review r ON r.dish_id=d.id WHERE r.created_at>=?",
                (rs,n)->new Scope(rs.getString(1),rs.getLong(2)), Timestamp.valueOf(start)));
        scopes.addAll(jdbcTemplate.query("SELECT DISTINCT 'WINDOW',d.window_id FROM dish d JOIN review r ON r.dish_id=d.id WHERE d.window_id IS NOT NULL AND r.created_at>=?",
                (rs,n)->new Scope(rs.getString(1),rs.getLong(2)), Timestamp.valueOf(start)));
        scopes.addAll(jdbcTemplate.query("SELECT DISTINCT 'CANTEEN',d.canteen_id FROM dish d JOIN review r ON r.dish_id=d.id WHERE d.canteen_id IS NOT NULL AND r.created_at>=?",
                (rs,n)->new Scope(rs.getString(1),rs.getLong(2)), Timestamp.valueOf(start)));
        for (Scope scope : scopes) for (String dimension : ReviewAspectParser.DIMENSIONS) refresh(scope, dimension);
    }

    public void refresh(Scope scope, String dimension) {
        LocalDateTime end = LocalDateTime.now();
        LocalDateTime recentStart = end.minusDays(7);
        LocalDateTime baselineStart = recentStart.minusDays(28);
        Stats recent = stats(scope, dimension, recentStart, end);
        Stats baseline = stats(scope, dimension, baselineStart, recentStart);
        boolean triggered = recent.negative >= minNegative && recent.reviews >= minReviews
                && recent.users >= minUsers && recent.rate() >= minRate
                && (baseline.reviews < minReviews || recent.rate() >= baseline.rate() + minIncrease);
        List<Long> ids = evidenceIds(scope, dimension, recentStart, end);
        Optional<IssueWarningView> existing = findActive(scope, dimension);
        if (triggered) {
            if (existing.isPresent()) {
                jdbcTemplate.update("UPDATE issue_warning SET recent_negative_count=?,recent_review_count=?,recent_problem_rate=?," +
                                "recent_distinct_users=?,baseline_negative_count=?,baseline_review_count=?,baseline_problem_rate=?," +
                                "recent_start=?,recent_end=?,baseline_start=?,baseline_end=?,evidence_review_ids=?::jsonb," +
                                "below_threshold_count=0,updated_at=CURRENT_TIMESTAMP WHERE id=?",
                        recent.negative,recent.reviews,recent.rate(),recent.users,baseline.negative,baseline.reviews,
                        baseline.reviews==0?null:baseline.rate(),ts(recentStart),ts(end),ts(baselineStart),ts(recentStart),
                        json(ids),existing.get().id());
            } else {
                try {
                    jdbcTemplate.update("INSERT INTO issue_warning(scope_type,scope_id,dimension,recent_negative_count,recent_review_count," +
                                    "recent_problem_rate,recent_distinct_users,baseline_negative_count,baseline_review_count,baseline_problem_rate," +
                                    "recent_start,recent_end,baseline_start,baseline_end,evidence_review_ids) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?::jsonb)",
                            scope.type(),scope.id(),dimension,recent.negative,recent.reviews,recent.rate(),recent.users,
                            baseline.negative,baseline.reviews,baseline.reviews==0?null:baseline.rate(),ts(recentStart),ts(end),
                            ts(baselineStart),ts(recentStart),json(ids));
                } catch (org.springframework.dao.DuplicateKeyException ignored) {
                    // 并发任务已由部分唯一索引去重，下轮刷新更新同一活动预警。
                }
            }
        } else existing.ifPresent(warning -> {
            int misses = warningBelowThresholdCount(warning.id()) + 1;
            jdbcTemplate.update("UPDATE issue_warning SET below_threshold_count=?,status=CASE WHEN ?>=2 THEN 'RESOLVED' ELSE status END," +
                    "resolved_at=CASE WHEN ?>=2 THEN CURRENT_TIMESTAMP ELSE resolved_at END,updated_at=CURRENT_TIMESTAMP WHERE id=?",
                    misses,misses,misses,warning.id());
        });
    }

    private Stats stats(Scope scope, String dimension, LocalDateTime start, LocalDateTime end) {
        String scopeCondition = scopeCondition(scope);
        Map<String,Object> r = jdbcTemplate.queryForMap("""
                WITH visible_review AS (
                  SELECT r.id,r.user_id FROM review r JOIN dish d ON d.id=r.dish_id
                  WHERE r.status='VISIBLE' AND r.created_at>=? AND r.created_at<? AND %s
                ), negative_review AS (
                  SELECT DISTINCT vr.id FROM visible_review vr
                  JOIN review_ai_analysis a ON a.review_id=vr.id AND a.status='SUCCESS' AND a.analyzed_at>=(
                    SELECT updated_at FROM review WHERE id=vr.id)
                  JOIN review_aspect_result ar ON ar.analysis_id=a.id
                  WHERE ar.dimension=? AND ar.sentiment='NEGATIVE' AND ar.evidence_verified=TRUE
                ) SELECT (SELECT COUNT(*) FROM visible_review) reviews,(SELECT COUNT(*) FROM negative_review) negatives,
                (SELECT COUNT(DISTINCT vr.user_id) FROM visible_review vr JOIN negative_review nr ON nr.id=vr.id) users
                """.formatted(scopeCondition), ts(start),ts(end),scope.id(),dimension);
        return new Stats(((Number)r.get("reviews")).intValue(),((Number)r.get("negatives")).intValue(),
                ((Number)r.get("users")).intValue());
    }

    private List<Long> evidenceIds(Scope scope,String dimension,LocalDateTime start,LocalDateTime end) {
        return jdbcTemplate.queryForList("SELECT r.id FROM review r JOIN dish d ON d.id=r.dish_id " +
                "JOIN review_ai_analysis a ON a.review_id=r.id AND a.status='SUCCESS' AND a.analyzed_at>=r.updated_at " +
                "JOIN review_aspect_result ar ON ar.analysis_id=a.id WHERE r.status='VISIBLE' AND r.created_at>=? AND r.created_at<? " +
                "AND "+scopeCondition(scope)+" AND ar.dimension=? AND ar.sentiment='NEGATIVE' AND ar.evidence_verified=TRUE " +
                "ORDER BY r.created_at DESC LIMIT 5",Long.class,ts(start),ts(end),scope.id(),dimension);
    }

    private String scopeCondition(Scope scope) {
        return switch (scope.type()) {
            case "DISH" -> "d.id=?";
            case "WINDOW" -> "d.window_id=?";
            case "CANTEEN" -> "d.canteen_id=?";
            default -> throw new IllegalArgumentException("未知统计范围");
        };
    }

    public AspectOverview overview() {
        Map<String,Object> state = jdbcTemplate.queryForMap("SELECT COUNT(*) FILTER(WHERE a.status='SUCCESS') analyzed," +
                "COUNT(*) FILTER(WHERE a.status='PENDING') pending,COUNT(*) FILTER(WHERE a.status='FAILED') failed " +
                "FROM review r LEFT JOIN review_ai_analysis a ON a.review_id=r.id WHERE r.status='VISIBLE'");
        List<AspectOverview.Item> dimensions = jdbcTemplate.query("""
                SELECT ar.dimension,COUNT(*) FILTER(WHERE ar.sentiment='POSITIVE') positive,
                COUNT(*) FILTER(WHERE ar.sentiment='NEUTRAL') neutral,COUNT(*) FILTER(WHERE ar.sentiment='NEGATIVE') negative,
                COUNT(*) total FROM review r JOIN review_ai_analysis a ON a.review_id=r.id AND a.status='SUCCESS' AND a.analyzed_at>=r.updated_at
                JOIN review_aspect_result ar ON ar.analysis_id=a.id AND ar.evidence_verified=TRUE
                WHERE r.status='VISIBLE' GROUP BY ar.dimension
                """,(rs,n)->{
            long total=rs.getLong("total");
            return new AspectOverview.Item(rs.getString("dimension"),rs.getLong("positive"),rs.getLong("neutral"),
                    rs.getLong("negative"),total,total==0?BigDecimal.ZERO:BigDecimal.valueOf(rs.getLong("negative"))
                    .divide(BigDecimal.valueOf(total),4,RoundingMode.HALF_UP));
        });
        return new AspectOverview(((Number)state.get("analyzed")).longValue(),((Number)state.get("pending")).longValue(),
                ((Number)state.get("failed")).longValue(),dimensions);
    }

    public PageBean<IssueWarningView> page(WarningQueryDTO query) {
        StringBuilder where=new StringBuilder(" WHERE 1=1");
        List<Object> args=new ArrayList<>();
        addFilter(where,args,"w.scope_type",query.getScopeType());
        addFilter(where,args,"w.dimension",query.getDimension());
        addFilter(where,args,"w.status",query.getStatus());
        Long total=jdbcTemplate.queryForObject("SELECT COUNT(*) FROM issue_warning w"+where,Long.class,args.toArray());
        List<Object> pageArgs=new ArrayList<>(args);
        pageArgs.add(query.getSize());pageArgs.add((query.getPage()-1)*query.getSize());
        List<IssueWarningView> list=jdbcTemplate.queryForList("SELECT w.* FROM issue_warning w"+where+
                " ORDER BY w.updated_at DESC,w.id DESC LIMIT ? OFFSET ?",pageArgs.toArray()).stream().map(this::toView).toList();
        long count=total==null?0:total;
        return new PageBean<>(list,query.getPage(),query.getSize(),count,count==0?0:(count+query.getSize()-1)/query.getSize());
    }

    public IssueWarningView detail(Long id) {
        List<Map<String,Object>> rows=jdbcTemplate.queryForList("SELECT * FROM issue_warning WHERE id=?",id);
        if(rows.isEmpty())throw new BizException("预警不存在",404);
        return toView(rows.get(0));
    }

    public void updateStatus(Long id,String newStatus) {
        detail(id);
        jdbcTemplate.update("UPDATE issue_warning SET status=?,resolved_at=CASE WHEN ?='RESOLVED' THEN CURRENT_TIMESTAMP ELSE NULL END," +
                "updated_at=CURRENT_TIMESTAMP WHERE id=?",newStatus,newStatus,id);
    }

    public IssueWarningView generateAdvice(Long id,String adminKey) {
        rateLimiter.checkAdviceRequest(adminKey);
        IssueWarningView warning=detail(id);
        Map<String,Object> snapshot=new LinkedHashMap<>();
        snapshot.put("scope",warning.scopeType()+":"+warning.scopeName());
        snapshot.put("dimension",warning.dimension());
        snapshot.put("recentNegative",warning.recentNegativeCount());
        snapshot.put("recentReviews",warning.recentReviewCount());
        snapshot.put("recentProblemRate",warning.recentProblemRate());
        snapshot.put("distinctUsers",warning.recentDistinctUsers());
        snapshot.put("baselineReviews",warning.baselineReviewCount());
        snapshot.put("baselineProblemRate",warning.baselineProblemRate());
        snapshot.put("evidence",warning.evidences().stream().map(ReviewEvidence::evidenceText).toList());
        try {
            var response=chatModel.chat(List.of(SystemMessage.from("你是食堂管理分析助手。只能根据给定统计快照提出可能原因和核查步骤，" +
                    "不得把可能原因写成已证实事实，不得声称已执行整改。只输出 JSON。"),UserMessage.from(
                    "输出 {\"summary\":\"50字内概括\",\"possibleCauses\":[\"可能原因\"],\"verificationSteps\":[\"核查动作\"],\"suggestions\":[\"管理建议\"]}。" +
                            "每项数组1至3条，每条80字内。数据："+objectMapper.writeValueAsString(snapshot))));
            WarningAdviceRaw raw=objectMapper.readValue(response.aiMessage().text(),WarningAdviceRaw.class);
            Map<String,Object> advice=new LinkedHashMap<>();
            advice.put("summary",limit(raw.getSummary(),100));
            advice.put("possibleCauses",limits(raw.getPossibleCauses()));
            advice.put("verificationSteps",limits(raw.getVerificationSteps()));
            advice.put("suggestions",limits(raw.getSuggestions()));
            advice.put("dataSnapshot",snapshot);
            if(raw.getSummary()==null||raw.getSummary().isBlank())throw new IllegalArgumentException("建议摘要为空");
            jdbcTemplate.update("UPDATE issue_warning SET advice_json=?::jsonb,advice_model=?,advice_prompt_version=?," +
                    "advice_generated_at=CURRENT_TIMESTAMP,updated_at=CURRENT_TIMESTAMP WHERE id=?",json(advice),modelName,ADVICE_PROMPT_VERSION,id);
            return detail(id);
        } catch (Exception e) {
            throw new AiServiceException("AI 管理建议生成失败",e);
        }
    }

    private Optional<IssueWarningView> findActive(Scope scope,String dimension) {
        return jdbcTemplate.queryForList("SELECT * FROM issue_warning WHERE scope_type=? AND scope_id=? AND dimension=? AND status<>'RESOLVED'",
                scope.type(),scope.id(),dimension).stream().findFirst().map(this::toView);
    }
    private int warningBelowThresholdCount(Long id){return jdbcTemplate.queryForObject("SELECT below_threshold_count FROM issue_warning WHERE id=?",Integer.class,id);}
    private IssueWarningView toView(Map<String,Object> r) {
        Long id=((Number)r.get("id")).longValue();Long scopeId=((Number)r.get("scope_id")).longValue();
        String scopeType=(String)r.get("scope_type");String scopeName=scopeName(scopeType,scopeId);
        List<ReviewEvidence> evidence=readIds(r.get("evidence_review_ids")).stream().flatMap(reviewId->evidence(reviewId,(String)r.get("dimension")).stream()).toList();
        JsonNode advice=readJson(r.get("advice_json"));
        return new IssueWarningView(id,scopeType,scopeId,scopeName,(String)r.get("dimension"),intValue(r.get("recent_negative_count")),
                intValue(r.get("recent_review_count")),(BigDecimal)r.get("recent_problem_rate"),intValue(r.get("recent_distinct_users")),
                intValue(r.get("baseline_negative_count")),intValue(r.get("baseline_review_count")),(BigDecimal)r.get("baseline_problem_rate"),
                time(r.get("recent_start")),time(r.get("recent_end")),(String)r.get("status"),evidence,advice,time(r.get("updated_at")));
    }
    private List<ReviewEvidence> evidence(Long reviewId,String dimension) {
        return jdbcTemplate.query("SELECT r.id,d.id dish_id,d.name,r.content,ar.dimension,ar.sentiment,ar.evidence_text,ar.evidence_start,ar.evidence_end,r.created_at " +
                "FROM review r JOIN dish d ON d.id=r.dish_id JOIN review_ai_analysis a ON a.review_id=r.id AND a.status='SUCCESS' AND a.analyzed_at>=r.updated_at " +
                "JOIN review_aspect_result ar ON ar.analysis_id=a.id AND ar.evidence_verified=TRUE WHERE r.id=? AND r.status='VISIBLE' AND ar.dimension=?",(rs,n)->
                new ReviewEvidence(rs.getLong("id"),rs.getLong("dish_id"),rs.getString("name"),rs.getString("content"),rs.getString("dimension"),
                        rs.getString("sentiment"),rs.getString("evidence_text"),rs.getInt("evidence_start"),rs.getInt("evidence_end"),rs.getTimestamp("created_at").toString()),reviewId,dimension);
    }
    private String scopeName(String type,Long id){
        String table=switch(type){case "DISH"->"dish";case "WINDOW"->"canteen_window";case "CANTEEN"->"canteen";default->throw new BizException("范围不合法",400);};
        List<String> names=jdbcTemplate.queryForList("SELECT name FROM "+table+" WHERE id=?",String.class,id);return names.isEmpty()?"已删除对象":names.get(0);
    }
    private void addFilter(StringBuilder where,List<Object> args,String column,String value){if(value!=null){where.append(" AND ").append(column).append("=?");args.add(value);}}
    private List<Long> readIds(Object value){try{return Arrays.stream(objectMapper.readValue(String.valueOf(value),Long[].class)).toList();}catch(Exception e){return List.of();}}
    private JsonNode readJson(Object value){try{return value==null?null:objectMapper.readTree(String.valueOf(value));}catch(Exception e){return null;}}
    private String json(Object value){try{return objectMapper.writeValueAsString(value);}catch(Exception e){throw new IllegalArgumentException(e);}}
    private int intValue(Object o){return o==null?0:((Number)o).intValue();}
    private LocalDateTime time(Object o){return o==null?null:((Timestamp)o).toLocalDateTime();}
    private Timestamp ts(LocalDateTime t){return Timestamp.valueOf(t);}
    private String limit(String value,int max){if(value==null)return "";String s=value.strip();return s.length()>max?s.substring(0,max):s;}
    private List<String> limits(List<String> values){return values==null?List.of():values.stream().filter(Objects::nonNull).map(s->limit(s,80)).filter(s->!s.isBlank()).limit(3).toList();}

    public record Scope(String type,Long id){}
    private record Stats(int reviews,int negative,int users){double rate(){return reviews==0?0:(double)negative/reviews;}}
}
