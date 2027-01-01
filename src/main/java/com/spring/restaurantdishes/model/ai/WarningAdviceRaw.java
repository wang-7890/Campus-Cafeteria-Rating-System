package com.spring.restaurantdishes.model.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class WarningAdviceRaw {
    private String summary;
    private List<String> possibleCauses;
    private List<String> verificationSteps;
    private List<String> suggestions;
}
