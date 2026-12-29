package com.example.ai.evaluation;

public interface RagEvaluationRunner {

    EvaluationReport evaluate(
            String tenantId,
            String question,
            boolean expectedAbstention
    );
}
