package com.example.ai.service;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TextEmbeddingService {

    private final EmbeddingModel embeddingModel;

    public TextEmbeddingService(
            EmbeddingModel embeddingModel) {

        this.embeddingModel = embeddingModel;
    }

    public float[] generateEmbedding(String text) {

        return embeddingModel.embed(text);
    }

    public List<float[]> generateBatchEmbeddings(
            List<String> texts) {

        return embeddingModel.embed(texts);
    }

    public int getDimensions() {

        return embeddingModel.dimensions();
    }
}