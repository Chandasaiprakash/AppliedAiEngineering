-- Apply as table owner after Spring AI creates vector_store.
CREATE INDEX IF NOT EXISTS vector_store_scope_idx ON vector_store
    ((metadata ->> 'tenant_id'), (metadata ->> 'department'));
CREATE INDEX IF NOT EXISTS vector_store_text_idx ON vector_store
    USING gin (to_tsvector('english', coalesce(content,'')));

ALTER TABLE vector_store ENABLE ROW LEVEL SECURITY;
CREATE POLICY scoped_internal_documents ON vector_store FOR ALL
    USING (
        metadata ->> 'tenant_id' = nullif(current_setting('app.tenant_id', true), '')
        AND metadata ->> 'department' = nullif(current_setting('app.department', true), '')
        AND metadata ->> 'is_active' = 'true'
        AND metadata ->> 'document_status' = 'APPROVED'
        AND metadata ->> 'classification' = 'INTERNAL'
    );
-- PostgreSQL implicitly reuses USING as WITH CHECK for this ALL policy.
