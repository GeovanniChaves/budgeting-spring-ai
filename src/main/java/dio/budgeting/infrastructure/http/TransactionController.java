package dio.budgeting.infrastructure.http;

import dio.budgeting.application.ListTransactionsByCategoryUseCase;
import dio.budgeting.application.PersistTransactionUseCase;
import dio.budgeting.domain.Category;
import dio.budgeting.infrastructure.ai.AudioSpeechService;
import dio.budgeting.infrastructure.ai.AudioTranscriptionService;
import dio.budgeting.infrastructure.ai.BudgetingChatService;
import dio.budgeting.infrastructure.http.request.TransactionRequest;
import dio.budgeting.infrastructure.http.response.TransactionResponse;
import jakarta.validation.Valid;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/transactions")
public class TransactionController {
    private static final long MAX_AUDIO_SIZE = 10 * 1024 * 1024;
    private static final Set<String> SUPPORTED_AUDIO_TYPES = Set.of(
            "audio/mpeg",
            "audio/mp3",
            "audio/mp4",
            "audio/x-m4a",
            "video/mp4",
            "audio/mpga",
            "audio/x-mpeg",
            "audio/flac",
            "audio/x-flac",
            "audio/ogg",
            "application/ogg",
            "audio/wav",
            "audio/x-wav",
            "audio/wave",
            "audio/webm",
            "video/webm");

    private final PersistTransactionUseCase persistTransactionUseCase;
    private final ListTransactionsByCategoryUseCase listTransactionsByCategoryUseCase;

    private final AudioTranscriptionService audioTranscriptionService;
    private final BudgetingChatService budgetingChatService;
    private final AudioSpeechService audioSpeechService;

    public TransactionController(PersistTransactionUseCase persistTransactionUseCase,
                                 ListTransactionsByCategoryUseCase listTransactionsByCategoryUseCase,
                                 AudioTranscriptionService audioTranscriptionService,
                                 BudgetingChatService budgetingChatService,
                                 AudioSpeechService audioSpeechService) {
        this.persistTransactionUseCase = persistTransactionUseCase;
        this.listTransactionsByCategoryUseCase = listTransactionsByCategoryUseCase;
        this.audioTranscriptionService = audioTranscriptionService;
        this.budgetingChatService = budgetingChatService;
        this.audioSpeechService = audioSpeechService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse createTransaction(@Valid @RequestBody TransactionRequest request) {
        var transaction = persistTransactionUseCase.execute(request.toInput());
        return TransactionResponse.from(transaction);
    }

    @GetMapping("/{category}")
    public List<TransactionResponse> readTransactions(@PathVariable Category category) {
        return listTransactionsByCategoryUseCase.execute(category).stream().map(TransactionResponse::from).toList();
    }

    @PostMapping(value = "/ai", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = "audio/mpeg")
    ResponseEntity<Resource> transcribe(@RequestParam("file") MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        if (file.getSize() > MAX_AUDIO_SIZE) {
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).build();
        }
        if (!isSupportedAudio(file)) {
            return ResponseEntity.badRequest().build();
        }

        var userMessage = audioTranscriptionService.transcribe(file.getResource());
        var result = budgetingChatService.respond(userMessage);

        byte[] audio = audioSpeechService.synthesize(result);
        var resource = new ByteArrayResource(audio);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("audio.mp3")
                                .build()
                                .toString())
                .body(resource);
    }

    private boolean isSupportedAudio(MultipartFile file) throws IOException {
        String contentType = file.getContentType();
        if (contentType == null) {
            return false;
        }

        contentType = contentType.toLowerCase().split(";")[0].trim();
        if (!SUPPORTED_AUDIO_TYPES.contains(contentType)) {
            return false;
        }

        byte[] header = file.getBytes();
        if (header.length < 12) {
            return isShortMp3(header);
        }

        if (startsWith(header, "fLaC")
                                || startsWith(header, "OggS")
                                || startsWith(header, "RIFF") && contains(header, 8, "WAVE")
                                || startsWith(header, new byte[]{(byte) 0x1A, 0x45, (byte) 0xDF, (byte) 0xA3})
                                || contains(header, 4, "ftyp")
                                || isMp3(header)
                                || startsWith(header, "ID3")) {
            return true;
        }

        return false;
    }

    private boolean isShortMp3(byte[] header) {
        return header.length >= 2 && isMp3(header);
    }

    private boolean isMp3(byte[] header) {
        if (header.length < 2) {
            return false;
        }
        int first = header[0] & 0xff;
        int second = header[1] & 0xff;
        return first == 0xff && (second & 0xe0) == 0xe0;
    }

    private boolean startsWith(byte[] header, String signature) {
        byte[] bytes = signature.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        return startsWith(header, bytes);
    }

    private boolean startsWith(byte[] header, byte[] signature) {
        if (header.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (header[i] != signature[i]) {
                                return false;
            }
        }
        return true;
    }

    private boolean contains(byte[] header, int offset, String signature) {
        if (header.length < offset + 4) {
            return false;
        }
        byte[] bytes = signature.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        for (int i = 0; i < bytes.length; i++) {
            if (header[offset + i] != bytes[i]) {
                                return false;
            }
        }
        return true;
    }
}
