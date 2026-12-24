package dio.budgeting.infrastructure.ai;

import org.springframework.ai.audio.tts.TextToSpeechModel;
import org.springframework.stereotype.Service;

@Service
public class AudioSpeechService {
    private final TextToSpeechModel textToSpeechModel;

    public AudioSpeechService(TextToSpeechModel textToSpeechModel) {
        this.textToSpeechModel = textToSpeechModel;
    }

    public byte[] synthesize(String text) {
        return textToSpeechModel.call(text);
    }
}
