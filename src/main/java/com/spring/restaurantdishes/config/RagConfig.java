package com.spring.restaurantdishes.config;

import dev.langchain4j.model.embedding.onnx.OnnxEmbeddingModel;
import dev.langchain4j.model.embedding.onnx.PoolingMode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * RAG 本地向量模型配置。
 * BGE-M3 只在当前 JVM 中加载一次，业务代码通过 EmbeddingModel 接口使用。
 */
@Configuration
public class RagConfig {

    @Bean
    public OnnxEmbeddingModel embeddingModel(
            @Value("${app.ai.embedding.model-path}") String modelPath,
            @Value("${app.ai.embedding.tokenizer-path}") String tokenizerPath) {
        Path model = Path.of(modelPath).toAbsolutePath().normalize();
        Path tokenizer = Path.of(tokenizerPath).toAbsolutePath().normalize();
        requireFile(model, "BGE-M3 ONNX 模型");
        requireFile(tokenizer, "BGE-M3 分词器");

        // BGE-M3 使用 CLS 池化；向量归一化由 LangChain4j 默认完成，便于 PG 做余弦检索。
        return new OnnxEmbeddingModel(model.toString(), tokenizer.toString(), PoolingMode.CLS);
    }

    private void requireFile(Path path, String description) {
        if (!Files.isRegularFile(path)) {
            throw new IllegalStateException(description + "不存在：" + path
                    + "。请先按 docs/API文档-v2.2-新增接口.md 的说明下载模型文件。");
        }
    }
}
