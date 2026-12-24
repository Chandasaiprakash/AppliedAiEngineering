package com.example.ai.controller;

import com.example.ai.dto.ChatRequest;
import com.example.ai.service.AiStreamingService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;

import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
@Slf4j
public class AiStreamingController {

    private final AiStreamingService streamingService;

    @PostMapping(
            value = "/stream",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    public Flux<ServerSentEvent<String>> stream(
            @Valid @RequestBody ChatRequest request) {

        return streamingService
                .streamResponse(request.message())

                .map(chunk ->
                        ServerSentEvent.<String>builder(chunk)
                                .event("token")
                                .build()
                )

                .concatWithValues(
                        ServerSentEvent.<String>builder("[DONE]")
                                .event("done")
                                .build()
                )

                .onErrorResume(ex -> {

                    log.error("AI streaming failed", ex);

                    return Flux.just(
                            ServerSentEvent.<String>builder(
                                            "AI response generation failed"
                                    )
                                    .event("error")
                                    .build()
                    );
                });
    }
}