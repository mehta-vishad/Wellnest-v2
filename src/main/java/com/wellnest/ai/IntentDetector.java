package com.wellnest.ai;

import java.util.regex.Pattern;

/**
 * Simple intent detection using pattern matching
 */
public class IntentDetector {
    
    private final Pattern wellnessPatterns = Pattern.compile(
        "(?i).*(stress|anxiety|mood|feeling|journal|reflect|mindful|breath|meditation|overwhelm|panic|emotion|mental|wellness).*"
    );
    
    private final Pattern productivityPatterns = Pattern.compile(
        "(?i).*(study|plan|deadline|exam|assignment|project|learn|tip|focus|productivity|schedule|organize|crash.*plan|prepare|preparation|math|algorithm|code|coding|practice).*"
    );
    
    public String detectIntent(String query) {
        if (wellnessPatterns.matcher(query).matches()) {
            return "wellness";
        } else if (productivityPatterns.matcher(query).matches()) {
            return "productivity";
        } else {
            return "unknown";
        }
    }
}
