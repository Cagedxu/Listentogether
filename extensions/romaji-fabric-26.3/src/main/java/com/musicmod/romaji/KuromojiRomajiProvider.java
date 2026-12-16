package com.musicmod.romaji;

import com.atilika.kuromoji.ipadic.Token;
import com.atilika.kuromoji.ipadic.Tokenizer;
import com.musicmod.api.RomajiProvider;

/** 使用 Kuromoji + IPADIC 取得汉字读音，再转成罗马音。 */
public class KuromojiRomajiProvider implements RomajiProvider {
    private final Tokenizer tokenizer = new Tokenizer();

    @Override
    public boolean canHandle(String text) {
        return text != null && KanaRomaji.containsJapanese(text);
    }

    @Override
    public String romanize(String text) {
        if (text == null || text.isBlank()) return text;
        StringBuilder reading = new StringBuilder();
        for (Token token : tokenizer.tokenize(text)) {
            String r = token.getReading();
            if (r == null || r.isEmpty() || "*".equals(r)) r = token.getSurface();
            reading.append(r);
        }
        return KanaRomaji.romanize(reading.toString());
    }
}
