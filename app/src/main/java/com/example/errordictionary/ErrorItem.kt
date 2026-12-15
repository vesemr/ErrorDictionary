package com.example.errordictionary;

public class ErrorItem {
    private final String code;
    private final String category;
    private final String enDefinition;
    private final String trRootCause;
    private final String trSolution;
    private final String codeExample;

    public ErrorItem(String code, String category, String enDefinition,
                     String trRootCause, String trSolution, String codeExample) {
        this.code = code;
        this.category = category;
        this.enDefinition = enDefinition;
        this.trRootCause = trRootCause;
        this.trSolution = trSolution;
        this.codeExample = codeExample;
    }

    public String getCode() { return code; }
    public String getCategory() { return category; }
    public String getEnDefinition() { return enDefinition; }
    public String getTrRootCause() { return trRootCause; }
    public String getTrSolution() { return trSolution; }
    public String getCodeExample() { return codeExample; }
}