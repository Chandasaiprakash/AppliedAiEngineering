package com.example.ai.evaluation;

import com.example.ai.security.UserContext;

public interface RagEvaluationRunner {

    EvaluationReport evaluate(
            UserContext user,
            String question,
            boolean expectedAbstention
    );
}
