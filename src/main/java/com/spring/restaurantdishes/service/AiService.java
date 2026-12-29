package com.spring.restaurantdishes.service;

import com.spring.restaurantdishes.model.VO.AiDraft;
import com.spring.restaurantdishes.model.VO.AiRecommendResult;
import com.spring.restaurantdishes.model.VO.AiSummary;
import com.spring.restaurantdishes.model.DTO.AiDraftRequest;
import com.spring.restaurantdishes.model.Result;

public interface AiService {
    Result<AiDraft> aiDraft(AiDraftRequest request);

    Result<AiSummary> aiSummary(Long id);

    Result<AiRecommendResult> AiRecommend(Long id);
}
