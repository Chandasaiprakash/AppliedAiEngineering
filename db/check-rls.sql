-- Run only in disposable CI database after the migration.
BEGIN;
CREATE ROLE rag_ci_reader NOLOGIN NOSUPERUSER NOBYPASSRLS;
GRANT SELECT, INSERT ON vector_store TO rag_ci_reader;
INSERT INTO vector_store (id, content, metadata)
SELECT gen_random_uuid(), 'ci-test', jsonb_build_object('tenant_id',tenant,
    'department','PAYMENTS','is_active',true,'document_status','APPROVED',
    'classification','INTERNAL')
FROM (VALUES ('ci-A'),('ci-B')) AS tenants(tenant);
SET LOCAL ROLE rag_ci_reader;
DO $$
BEGIN
    IF EXISTS (SELECT FROM vector_store) THEN RAISE EXCEPTION 'unscoped read'; END IF;
    PERFORM set_config('app.tenant_id','ci-A',true);
    PERFORM set_config('app.department','PAYMENTS',true);
    IF (SELECT count(*) FROM vector_store) <> 1 OR
       EXISTS (SELECT FROM vector_store WHERE metadata->>'tenant_id' <> 'ci-A')
    THEN RAISE EXCEPTION 'tenant scope failed'; END IF;
    BEGIN
        INSERT INTO vector_store(id, content, metadata)
        VALUES(gen_random_uuid(), 'denied', '{"tenant_id":"ci-B","department":"PAYMENTS","is_active":true,"classification":"INTERNAL","document_status":"APPROVED"}');
        RAISE EXCEPTION 'cross-tenant insert succeeded';
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;
END $$;
ROLLBACK;
