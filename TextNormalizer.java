package vn.namtrinh.assistant.util;

import java.text.Normalizer;
import java.util.Locale;

public final class TextNormalizer {
    private TextNormalizer(){}
    public static String fold(String value){
        if(value==null)return "";
        String s=Normalizer.normalize(value.toLowerCase(new Locale("vi","VN")),Normalizer.Form.NFD).replaceAll("\\p{M}+","");
        return s.replace('đ','d').replaceAll("\\s+"," ").trim();
    }
}
