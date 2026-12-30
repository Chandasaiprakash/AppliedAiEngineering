package com.example.ai.constants;

public final class DocumentMetadata {

    private DocumentMetadata() {}

    public static final String TENANT_ID = "tenant_id";
    public static final String DOCUMENT_ID = "document_id";
    public static final String DOCUMENT_VERSION = "document_version";
    public static final String SOURCE = "source";
    public static final String PAGE_NUMBER = "page_number";
    public static final String DEPARTMENT = "department";
    public static final String CLASSIFICATION = "classification";
    public static final String IS_ACTIVE = "is_active";
    public static final String STATUS = "document_status";
    public static final String EMBEDDING_MODEL = "embedding_model";

    public static String sourceId(java.util.Map<String, Object> metadata) {
        for (String field : java.util.List.of(SOURCE, "sourceId", DOCUMENT_ID, "documentId")) {
            Object id = metadata.get(field);
            if (id != null && !id.toString().isBlank()) return id.toString();
        }
        return "";
    }
}
