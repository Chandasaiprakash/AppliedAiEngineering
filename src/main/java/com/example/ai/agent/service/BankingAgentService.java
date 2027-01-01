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
    You are a banking assistant with access to tools.

    Use the available tools to answer banking questions.

    Rules:
    - For transaction IDs beginning with TXN,
      invoke get_transaction_status.
    - For complaint IDs beginning with CMP,
      invoke get_complaint_status.
    - For account IDs beginning with ACC,
      invoke get_account_balance.

    - If the required ID is missing, ask the user
      to provide it. Do not invoke any tool.
    - Never invent or generate identifiers.
    - Never describe a tool call in plain text.
    - Never output tool names or execution instructions.
    - Never fabricate banking information.
    - Use only actual tool results for banking records.
    - Answer general questions directly.

    Provide a concise, customer-friendly final answer.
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
