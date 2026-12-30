# Applied AI Engineering

Java 21, Spring AI, Ollama and PostgreSQL with pgvector. The default service uses local PostgreSQL at `localhost:5432/ragdb` and local Ollama at port 11434.

## Local setup

1. Install pgvector on PostgreSQL. Create the configured local database and role and enable the vector extension. Spring AI initializes the table on startup. Allow the bootstrap role to create the required schema objects.
2. Run `ollama pull qwen3:1.7b` and `ollama pull embeddinggemma`. Start Ollama.
3. Set `JWT_ISSUER_URI` to your actual issuer. Tokens need audience `enterprise-ai-copilot`. Knowledge requests require nonblank `sub`, `tenant_id` and `department` claims.
4. Run `.\mvnw.cmd spring-boot:run` on Windows or `sh mvnw spring-boot:run` on Linux. Check `GET /actuator/health`.

Use bearer tokens with these scopes. All routes below use POST.

| Route | Scope | Body |
| --- | --- | --- |
| /api/v1/knowledge/documents | rag.write and rag.publish | Multipart file part named file, reviewed internal PDF up to 10 MB |
| /api/v1/knowledge/search, /hybrid-search, /advanced-search under the same prefix | rag.read | JSON query string field |
| /api/rag/ask | rag.read | JSON question string field |
| /api/v1/knowledge/ask and /api/v1/knowledge/hybridask | rag.read | JSON question, semantic and hybrid respectively |
| /api/rag/evaluate | rag.evaluate | JSON question and expectedAbstention boolean |
| Chat, streaming, ticket and embedding routes | ai.use | See request DTOs |

Grant publish only to trusted reviewers. Publishing marks chunks active, APPROVED and INTERNAL. Re-upload legacy PDFs under the correct identity. Existing rows missing scope fields are excluded. Identical uploads reuse IDs within one tenant and department. A changed PDF gets a new identity, so retire obsolete versions separately.

## Retrieval and evidence

Set APP_RAG_STRATEGY to SEMANTIC, LEXICAL, HYBRID (default) or RERANKED. Each branch filters by scope before ranking. Hybrid combines cosine distance and PostgreSQL English full-text rank using reciprocal rank fusion with k=60. The lightweight reranker considers up to 20 fused hits and returns five by default. It uses token overlap. The evidence budget of 3,200 characters is a heuristic. Monitor truncation with the configured 2,048-token context. Citations validate references only. Verify factual support separately.

## Optional database enforcement

The app does not run Flyway automatically. After table initialization, use the table owner to run the SQL in db/migration once, or use Flyway CLI with `-locations=filesystem:db/migration` and a reviewed baseline at version 0 for a populated schema. The migration adds scope and full-text indexes and enables row-level security. Review any existing policies first, since permissive policies can combine. Back up before migrating.

Use a separate non-owner runtime role with schema USAGE, SELECT, INSERT and UPDATE on vector_store, without superuser or BYPASSRLS privileges. Set SPRING_AI_VECTORSTORE_PGVECTOR_INITIALIZE_SCHEMA=false after provisioning. Owners normally bypass RLS. Tenant settings are transaction-local. The application must supply verified scope and keep SQL access private. Publishing holds a transaction while Spring AI embeds and saves the batch.

## Verification

- `.\mvnw.cmd test` runs offline unit tests. Set RAG_TEST_URL to a disposable JDBC URL with credentials and the vector extension to include the database test.
- CI adds application startup, pgvector isolation, and the restricted-role checks in db/check-rls.sql. Use that script only on a disposable database.
- For model-backed tests set JWT_ISSUER_URI and start Ollama. Run `.\mvnw.cmd "-DexcludedGroups=none" "-Dtest=RagSecurityGoldenSetTest" test` for temporary two-tenant fixtures.
- Ingest the policy PDFs named in src/test/resources/rag-golden-cases.jsonl under local-dev and PAYMENTS. The PDFs are external. Run `.\mvnw.cmd "-DexcludedGroups=none" "-Dtest=GoldenSetEvaluationTest" test`. This runs the full answer pipeline and separately reports Precision@5, Recall@5, MRR and p95 retrieval latency for all four modes on labeled cases. The expected answer is printed for review. The pass gate checks retrieval hits, citation IDs and abstention behavior.
- Run RagRelevancyIntegrationTest separately for a local model relevance check. The same local model is used as judge.
