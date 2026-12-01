package com.speakit;

import java.util.List;
import java.util.Map;

public final class Languages {
   public static final List<Languages.Lang> ALL = List.of(
      vosk("en", "en_us", "English", "vosk-model-small-en-us-0.15"),
      vosk("de", "de_de", "Deutsch", "vosk-model-small-de-0.15"),
      vosk("es", "es_es", "Español", "vosk-model-small-es-0.42"),
      vosk("fr", "fr_fr", "Français", "vosk-model-small-fr-0.22"),
      vosk("it", "it_it", "Italiano", "vosk-model-small-it-0.22"),
      vosk("pt", "pt_br", "Português", "vosk-model-small-pt-0.3"),
      vosk("ru", "ru_ru", "Русский", "vosk-model-small-ru-0.22"),
      vosk("tr", "tr_tr", "Türkçe", "vosk-model-small-tr-0.3"),
      vosk("zh", "zh_cn", "中文", "vosk-model-small-cn-0.22"),
      vosk("zh-TW", "zh_tw", "繁體中文", "vosk-model-small-cn-0.22"),
      vosk("ja", "ja_jp", "日本語", "vosk-model-small-ja-0.22"),
      vosk("ko", "ko_kr", "한국어", "vosk-model-small-ko-0.22"),
      vosk("pl", "pl_pl", "Polski", "vosk-model-small-pl-0.22"),
      vosk("uk", "uk_ua", "Українська", "vosk-model-small-uk-v3-nano"),
      new Languages.Lang("no", List.of("no_no"), "Norsk", "", "https://huggingface.co/NbAiLab/nb-whisper-base/resolve/main/ggml-model-q5_0.bin"),
      new Languages.Lang("hu", List.of("hu_hu"), "Magyar", "", "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q5_1.bin"),
      new Languages.Lang("sv", List.of("sv_se"), "Svenska", "", "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q5_1.bin"),
      new Languages.Lang("fi", List.of("fi_fi"), "Suomi", "", "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q5_1.bin"),
      vosk("nl", "nl_nl", "Nederlands", "vosk-model-small-nl-0.22"),
      new Languages.Lang("da", List.of("da_dk"), "Dansk", "", "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q5_1.bin"),
      new Languages.Lang("el", List.of("el_gr"), "Ελληνικά", "", "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q5_1.bin"),
      new Languages.Lang("fil", List.of("fil_ph"), "Filipino", "", "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q5_1.bin"),
      new Languages.Lang("ar", List.of("ar_sa"), "العربية", "", "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q5_1.bin"),
      new Languages.Lang("yue", List.of("zh_hk"), "粵語", "", "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q5_1.bin"),
      vosk("cs", "cs_cz", "Čeština", "vosk-model-small-cs-0.4-rhasspy"),
      vosk("vi", "vi_vn", "Tiếng Việt", "vosk-model-small-vn-0.4"),
      vosk("ca", "ca_es", "Català", "vosk-model-small-ca-0.4"),
      vosk("eo", "eo_uy", "Esperanto", "vosk-model-small-eo-0.42"),
      vosk("hi", "hi_in", "हिन्दी", "vosk-model-small-hi-0.22"),
      vosk("kk", "kk_kz", "Қазақша", "vosk-model-small-kz-0.42"),
      vosk("uz", "uz_uz", "Oʻzbekcha", "vosk-model-small-uz-0.22"),
      new Languages.Lang("et", List.of("et_ee"), "Eesti", "", "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q5_1.bin")
   );
   public static final Map<String, List<String>> DIALECTS = Map.of(
      "es", List.of("es_es", "es_mx"), "fr", List.of("fr_fr", "fr_ca"), "pt", List.of("pt_br", "pt_pt")
   );

   private Languages() {
   }

   private static Languages.Lang vosk(String code, String mc, String selfName, String model) {
      return new Languages.Lang(code, List.of(mc), selfName, model, "");
   }

   public static String dialectName(String mcFile) {
      return switch (mcFile) {
         case "es_es" -> "España";
         case "es_mx" -> "Latinoamérica";
         case "fr_fr" -> "France";
         case "fr_ca" -> "Québec";
         case "pt_br" -> "Brasil";
         case "pt_pt" -> "Portugal";
         default -> mcFile;
      };
   }

   public static Languages.Lang of(String code) {
      for (Languages.Lang l : ALL) {
         if (l.code().equals(code)) {
            return l;
         }
      }

      return ALL.get(0);
   }

   public static boolean chinese(String code) {
      return "zh".equals(code) || "zh-TW".equals(code) || "yue".equals(code);
   }

   public static boolean known(String code) {
      return ALL.stream().anyMatch(l -> l.code().equals(code));
   }

   public static record Lang(String code, List<String> mcFiles, String selfName, String voskModel, String whisperModel) {
      public boolean english() {
         return this.code.equals("en");
      }

      public boolean offline() {
         return !this.voskModel.isEmpty() || !this.whisperModel.isEmpty();
      }

      public String mc() {
         return this.mcFiles.get(this.mcFiles.size() - 1);
      }
   }
}
