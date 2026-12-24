package dio.budgeting.application.input;

import dio.budgeting.domain.Category;
import org.springframework.ai.tool.annotation.ToolParam;

public record PersistTransactionInput(@ToolParam(description = "Descrição do gasto") String description,
                                      @ToolParam(description = "Valor inteiro do gasto em centavos; R$ 80,00 deve ser informado como 8000") long amount,
                                      @ToolParam(description = "Categoria de uma transação") Category category) {
    public PersistTransactionInput {
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Descrição obrigatória");
        }
        if (amount <= 0) {
            throw new IllegalArgumentException("O valor deve ser maior que zero");
        }
        if (category == null) {
            throw new IllegalArgumentException("Categoria obrigatória");
        }
    }
}
