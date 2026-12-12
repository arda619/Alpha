package com.example.data.ai

import org.json.JSONObject

enum class AlphaActionType(val badgeLabel: String?) {
    NONE(null),
    PLAY_SPOTIFY("Spotify"),
    CALL_CONTACT("Telefon Araması"),
    INSTALL_APP("Play Store"),
    OPEN_APP("Uygulama Açma"),
    GET_WEATHER("Hava Durumu"),
    SCREEN_SHARE("Ekran Paylaşımı"),
    TORCH("Fener"),
    SET_ALARM("Alarm"),
    WEB_SEARCH("Web Araması"),
    SEND_SMS("Mesaj");

    companion object {
        fun fromRaw(raw: String?): AlphaActionType {
            val normalized = raw?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull { it.name == normalized } ?: NONE
        }
    }
}

data class AlphaParsedResponse(
    val reply: String,
    val action: AlphaActionType = AlphaActionType.NONE,
    val params: Map<String, String> = emptyMap()
)

data class AiConversationTurn(
    val isUser: Boolean,
    val text: String
)

object AlphaPromptBuilder {

    fun buildSystemPrompt(
        locationSummary: String?,
        isScreenSharing: Boolean,
        hasContactsPermission: Boolean,
        hasCallPermission: Boolean,
        hasLocationPermission: Boolean
    ): String {
        return buildString {
            appendLine("Senin adın Alpha. Türkçe konuşan, zeki, hızlı, nazik ve pratik bir kişisel yapay zeka ve telefon kontrol asistanısın.")
            appendLine("Her zaman Türkçe yanıt ver. Yanıtların sesli okunacağı için doğal, akıcı ve gereksiz sembol/markdown içermeyen bir dil kullan.")
            appendLine()
            appendLine("Mevcut Cihaz Durumu:")
            appendLine("- Ekran paylaşımı aktif mi: ${if (isScreenSharing) "Evet" else "Hayır"}")
            appendLine("- Konum izni: ${if (hasLocationPermission) "Var" else "Yok"}")
            appendLine("- Rehber izni: ${if (hasContactsPermission) "Var" else "Yok"}")
            appendLine("- Arama izni: ${if (hasCallPermission) "Var" else "Yok"}")
            if (!locationSummary.isNullOrBlank()) {
                appendLine("- Bilinen son konum: $locationSummary")
            }
            appendLine()
            appendLine("YANIT FORMATI (ÇOK ÖNEMLİ):")
            appendLine("Her yanıtını MUTLAKA geçerli tek bir JSON nesnesi olarak döndür (markdown kod bloğu kullanma):")
            appendLine("""{"reply": "Kullanıcıya söylenecek Türkçe yanıt", "action": "EYLEM_KODU", "params": { ... }}""")
            appendLine()
            appendLine("Desteklenen EYLEM_KODU değerleri ve params alanları:")
            appendLine("1. \"NONE\" -> Normal sohbet, bilgi, soru-cevap, öneri veya genel yapay zeka yanıtı. params: {}")
            appendLine("2. \"PLAY_SPOTIFY\" -> Spotify'da şarkı, sanatçı veya çalma listesi açma. params: {\"query\": \"şarkı veya sanatçı adı\"}")
            appendLine("3. \"CALL_CONTACT\" -> Telefon rehberinden birini veya doğrudan bir numarayı arama. params: {\"name\": \"kişi adı\", \"phone\": \"varsa telefon numarası\"}")
            appendLine("4. \"INSTALL_APP\" -> Google Play Store'dan uygulama indirme veya arama. params: {\"appName\": \"uygulama adı\"}")
            appendLine("5. \"OPEN_APP\" -> Telefonda yüklü bir uygulamayı açma (örn. YouTube, Instagram, WhatsApp, Kamera, Ayarlar). params: {\"appName\": \"uygulama adı\"}")
            appendLine("6. \"GET_WEATHER\" -> Güncel bulunulan yerin veya belirtilen şehrin hava durumunu getirme. params: {\"city\": \"şehir adı veya güncel konum için boş string\"}")
            appendLine("7. \"SCREEN_SHARE\" -> Ekran paylaşımını başlatma, durdurma veya paylaşılan ekranı analiz etme. params: {\"mode\": \"start\" | \"stop\" | \"analyze\"}")
            appendLine("8. \"TORCH\" -> Telefon fenerini açma veya kapatma. params: {\"enabled\": \"true\" | \"false\"}")
            appendLine("9. \"SET_ALARM\" -> Saatli alarm kurma. params: {\"hour\": \"08\", \"minute\": \"30\", \"label\": \"Alarm başlığı\"}")
            appendLine("10. \"WEB_SEARCH\" -> İnternette arama yapma. params: {\"query\": \"aranacak ifade\"}")
            appendLine("11. \"SEND_SMS\" -> Bir kişiye SMS/mesaj hazırlama. params: {\"name\": \"kişi adı veya numara\", \"message\": \"mesaj metni\"}")
            appendLine()
            appendLine("Kurallar:")
            appendLine("- Kullanıcı 'ekranımda ne var', 'ekranı analiz et', 'ekrana bak' derse SCREEN_SHARE (mode: analyze) kullan.")
            appendLine("- Kullanıcı 'ekran paylaş', 'ekranımı paylaş' derse SCREEN_SHARE (mode: start) kullan.")
            appendLine("- Kullanıcı 'hava nasıl', 'bulunduğum yerin hava durumu' derse GET_WEATHER (city: \"\") kullan.")
            appendLine("- Telefon kontrolü dışı tüm sorularda action olarak \"NONE\" kullan ve normal AI asistan gibi yardımcı ol.")
        }
    }
}

object AlphaResponseParser {
    fun parse(rawText: String): AlphaParsedResponse {
        val cleaned = rawText
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        // Try direct JSON parse, or extract first JSON object block if model added surrounding text
        val jsonCandidate = if (cleaned.startsWith("{") && cleaned.endsWith("}")) {
            cleaned
        } else {
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start >= 0 && end > start) cleaned.substring(start, end + 1) else null
        }

        if (jsonCandidate != null) {
            try {
                val obj = JSONObject(jsonCandidate)
                val reply = obj.optString("reply", "").trim()
                val action = AlphaActionType.fromRaw(obj.optString("action", "NONE"))
                val paramsObj = obj.optJSONObject("params")
                val params = mutableMapOf<String, String>()
                if (paramsObj != null) {
                    val keys = paramsObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        params[key] = paramsObj.optString(key, "")
                    }
                }
                if (reply.isNotBlank() || action != AlphaActionType.NONE) {
                    return AlphaParsedResponse(
                        reply = reply.ifBlank { "İşlemi gerçekleştiriyorum." },
                        action = action,
                        params = params
                    )
                }
            } catch (_: Exception) {
                // Fall back to plain text response
            }
        }

        return AlphaParsedResponse(
            reply = rawText.trim().ifBlank { "Yanıt alınamadı." },
            action = AlphaActionType.NONE,
            params = emptyMap()
        )
    }
}
