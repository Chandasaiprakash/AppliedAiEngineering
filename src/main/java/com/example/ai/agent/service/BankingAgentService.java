package com.example.ai.agent.service;

import com.example.ai.agent.tool.BankingTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BankingAgentService {
    private static final String SYSTEM = """
            You are a read-only banking demo assistant. All records are synthetic.
            Use the matching tool for each payment (TXN), complaint (CMP) or balance (ACC) lookup.
            Use only IDs explicitly supplied by the user. Ask for any missing ID.
            Answer general questions without tools. Never call the same lookup twice.
            Use only returned facts. Report invalid IDs or missing records without guessing.
            Never claim to transfer funds, reverse a payment or create a complaint.
            Respond briefly and identify the data as demo data.
            """;

    private final ChatClient client;
    private final BankingTools tools;

    public BankingAgentService(ChatClient.Builder builder, BankingTools tools) {
        this.client = builder.build();
        this.tools = tools;
    }

    public String ask(String question) {
        String answer = client.prompt()
                .system(SYSTEM)
                .messages(new UserMessage(question))
                .tools(tools)
                .call()
                .content();
        if (answer == null || answer.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Agent returned an empty response");
        }
        return answer.strip();
    }
}
