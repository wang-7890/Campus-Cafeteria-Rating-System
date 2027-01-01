package com.spring.restaurantdishes.model.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class AspectAnalysisRaw {
    private List<Item> aspects;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Item {
        private String dimension;
        private String sentiment;
        private String evidenceText;
    }
}
