package dio.budgeting.infrastructure.ai;

import dio.budgeting.application.ListTransactionsByCategoryUseCase;
import dio.budgeting.application.PersistTransactionUseCase;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

@Service
public class BudgetingChatService {
    private final ChatClient chatClient;

    public BudgetingChatService(ChatClient.Builder chatClientBuilder,
                                PersistTransactionUseCase persistTransactionUseCase,
                                ListTransactionsByCategoryUseCase listTransactionsByCategoryUseCase,
                                @Value("classpath:prompts/system-message.st") Resource systemPrompt) {
        this.chatClient = chatClientBuilder
                .defaultSystem(systemPrompt)
                .defaultTools(persistTransactionUseCase, listTransactionsByCategoryUseCase)
                .build();
    }

    public String respond(String message) {
        return chatClient.prompt()
                .user(message)
                .call()
                .content();
    }
}
