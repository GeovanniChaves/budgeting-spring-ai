# Budgeting — Spring AI

API financeira desenvolvida como projeto final do módulo Spring AI da DIO. O projeto recebe comandos por áudio, utiliza inteligência artificial para interpretar solicitações de gastos e administra transações financeiras persistidas no MySQL.

O objetivo é integrar transcrição de voz, processamento de linguagem natural, execução de ferramentas da aplicação, persistência de dados e resposta em áudio sem fugir da separação em camadas.

## Tecnologias

- Java 21
- Spring Boot 4.0.5
- Spring AI 2.0.0-M4
- Spring Web
- Spring Data JPA
- Bean Validation com Jakarta Validation
- Gradle
- MySQL
- Docker Compose
- OpenAI:
  - Whisper para transcrição de áudio
  - ChatModel e ChatClient para interpretação das mensagens
  - Tool Calling para executar casos de uso da aplicação
  - Text-to-Speech para gerar áudio MP3

## Funcionalidades

- Transcrição de comandos de áudio com `TranscriptionModel` e Whisper.
- Processamento das mensagens em português com `ChatClient`.
- Registro e consulta de transações por meio de ferramentas anotadas com `@Tool`.
- Persistência das transações em MySQL com Spring Data JPA.
- Conversão da resposta textual em áudio MP3 com `TextToSpeechModel`.
- Representação monetária interna em centavos, utilizando `long`.
- Representação das respostas financeiras em reais, utilizando `BigDecimal`.

## Arquitetura

O projeto mantém uma organização em camadas:

```text
domain
  Regras e modelos centrais, identificadores e contratos de repositório.

application
  Casos de uso, entrada e saída das operações de aplicação.

infrastructure
  Adaptadores HTTP, integração com Spring AI e persistência JPA.
```

### Responsabilidades principais

- `dio.budgeting.domain`
  - Contém `Transaction`, `Category`, `TransactionId` e `TransactionRepository`.
  - Mantém as regras essenciais da transação.
- `dio.budgeting.application`
  - Contém os casos de uso de persistência e consulta.
  - Contém os registros `PersistTransactionInput` e `TransactionOutput`.
- `dio.budgeting.infrastructure.http`
  - Expõe os endpoints REST.
  - Faz a adaptação entre JSON/multipart e os casos de uso.
- `dio.budgeting.infrastructure.ai`
  - Contém os serviços de transcrição, ChatClient e Text-to-Speech.
- `dio.budgeting.infrastructure.persistence`
  - Implementa o repositório por meio de JPA.
  - Converte entidades persistidas em objetos do domínio.

O fluxo do endpoint de voz é:

```text
Áudio recebido
  -> Transcrição com Whisper
  -> Interpretação com ChatClient
  -> Execução de Tool Calling, quando necessária
  -> Conversão da resposta em áudio MP3
  -> Retorno ao cliente
```

## Pré-requisitos

- JDK 21
- Gradle Wrapper incluído no projeto
- Docker Desktop ou uma instalação local do MySQL
- Conta da OpenAI com acesso aos modelos utilizados
- Windows PowerShell ou Prompt de Comando

## Configuração do banco

O projeto utiliza as variáveis:

```text
DB_URL
DB_USERNAME
DB_PASSWORD
```

Sem `DB_URL`, o valor padrão é:

```text
jdbc:mysql://localhost:3306/transaction
```

O usuário padrão é `root`, e `DB_PASSWORD` não possui valor padrão.

### Usando Docker Compose

Na raiz do projeto, o Compose inicia o MySQL na porta `3307` e cria o banco `transaction`.

```bat
docker compose up -d
```

Quando o banco estiver disponível, informe as configurações para a aplicação com base no usuário configurado no Compose:

```bat
set DB_URL=jdbc:mysql://localhost:3307/transaction
set DB_USERNAME=app
set DB_PASSWORD=<senha-do-banco>
```

Não coloque a senha real diretamente em arquivos versionados.

### Usando MySQL local

Crie o banco:

```sql
CREATE DATABASE transaction;
```

Configure as variáveis conforme sua instalação:

```bat
set DB_URL=jdbc:mysql://localhost:3306/transaction
set DB_USERNAME=<usuario>
set DB_PASSWORD=<senha>
```

## Configuração da OpenAI

Defina a chave da API somente em uma variável de ambiente do Windows:

```bat
set OPENAI_API_KEY=<sua-chave>
```

No PowerShell, use:

```powershell
$env:OPENAI_API_KEY="<sua-chave>"
```

Não coloque credenciais no `application.properties`, no código-fonte ou no README.

A aplicação utiliza:

- Chat: `gpt-4o-mini`
- Transcrição: `whisper-1`
- Texto para fala: `gpt-4o-mini-tts`
- Voz: `nova`
- Velocidade: `1.2`
- Resposta de fala: MP3

## Execução no Windows

Na raiz do projeto:

```bat
gradlew.bat bootRun
```

Ou abra o projeto no VS Code e execute a aplicação Spring Boot pela configuração Java disponível.

Por padrão, a API será iniciada na porta configurada pelo Spring Boot.

## Endpoints

Base: `/transactions`

### Criar transação

```http
POST /transactions
Content-Type: application/json
```

Exemplo de corpo:

```json
{
  "description": "Compra no mercado",
  "category": "GROCERIES",
  "amount": 8000
}
```

`amount` deve ser informado em centavos. Por exemplo, R$ 80,00 corresponde a `8000`.

Categorias disponíveis:

- `GROCERIES`
- `PHARMA`
- `AUTO`

Resposta:

- Status: `201 Created`
- Corpo: `TransactionResponse`
- O campo monetário é retornado como número decimal em reais.

### Consultar transações por categoria

```http
GET /transactions/{category}
```

Exemplo:

```text
GET /transactions/GROCERIES
```

Resposta:

- Status: `200 OK`
- Corpo: lista de `TransactionResponse`

### Processar comando por áudio

```http
POST /transactions/ai
Content-Type: multipart/form-data
Accept: audio/mpeg
```

Parâmetro:

```text
file = arquivo de áudio
```

O arquivo deve:

- Não estar vazio.
- Possuir até 10 MB.
- Informar um MIME type compatível com áudio.
- Possuir uma assinatura binária compatível com o formato informado.

A implementação aceita os tipos de áudio associados a MP3, MP4/M4A, MPEG/MPGA, FLAC, OGG, WAV e WEBM. O formato deve ser reconhecido pelo Whisper e pelo validador da aplicação.

Respostas:

- `200 OK`: retorna o MP3 gerado com o nome `audio.mp3`.
- `400 Bad Request`: arquivo vazio ou formato inválido.
- `413 Payload Too Large`: arquivo maior que 10 MB.
- O conteúdo da resposta é servido como `audio/mpeg`.

## Validações

### Transações

Uma transação exige:

- Descrição não nula e não vazia.
- Descrição com tamanho máximo de 255 caracteres na entrada REST.
- Valor maior que zero em centavos.
- Categoria não nula.

Essas regras são aplicadas em mais de uma camada:

- Jakarta Validation em `TransactionRequest`.
- Validação no construtor compacto de `PersistTransactionInput`.
- Validação no domínio `Transaction`.

No Tool Calling, o modelo deve fornecer o campo `amount` como inteiro em centavos. Por exemplo, R$ 80,00 deve ser enviado como `8000`.

### Arquivos de áudio

O endpoint de IA valida:

- Presença do arquivo.
- Arquivo não vazio.
- Tamanho máximo de 10 MB.
- MIME type compatível.
- Assinatura binária compatível com o formato.

Os limites do multipart também estão configurados em `application.properties` para 10 MB por arquivo e por requisição.

## Compilação

Para compilar o projeto no Windows:

```bat
gradlew.bat compileJava
```
