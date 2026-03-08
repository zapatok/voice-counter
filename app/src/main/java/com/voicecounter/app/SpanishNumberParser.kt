package com.voicecounter.app

/**
 * Convierte texto en español (palabras o dígitos) a un número entero.
 * Maneja: dígitos directos, palabras simples, compuestos ("treinta y dos"),
 * y miles ("dos mil quinientos").
 */
object SpanishNumberParser {

    fun parse(text: String): Int? {
        val clean = text.trim().lowercase()

        // 1. Número escrito directamente con dígitos ("15", "200")
        clean.toIntOrNull()?.let { if (it > 0) return it }

        // 2. Buscar un número con dígitos dentro del texto ("son 15 cajas")
        Regex("""\b(\d+)\b""").findAll(clean).forEach { match ->
            match.groupValues[1].toIntOrNull()?.let { if (it > 0) return it }
        }

        // 3. Frase completa
        parsePhrase(clean)?.let { if (it > 0) return it }

        // 4. Buscar palabra por palabra
        for (word in clean.split(" ", ",", ".", ";", "-")) {
            WORD_MAP[word.trim()]?.let { if (it > 0) return it }
        }

        return null
    }

    // ── Diccionario de palabras ────────────────────────────────────────────────

    private val WORD_MAP = mapOf(
        "cero" to 0, "un" to 1, "uno" to 1, "una" to 1,
        "dos" to 2, "tres" to 3, "cuatro" to 4, "cinco" to 5,
        "seis" to 6, "siete" to 7, "ocho" to 8, "nueve" to 9,
        "diez" to 10, "once" to 11, "doce" to 12, "trece" to 13,
        "catorce" to 14, "quince" to 15,
        "dieciséis" to 16, "dieciseis" to 16,
        "diecisiete" to 17, "dieciocho" to 18, "diecinueve" to 19,
        "veinte" to 20,
        "veintiún" to 21, "veintiuno" to 21, "veintiuna" to 21,
        "veintidós" to 22, "veintidos" to 22,
        "veintitrés" to 23, "veintitres" to 23,
        "veinticuatro" to 24, "veinticinco" to 25,
        "veintiséis" to 26, "veintiseis" to 26,
        "veintisiete" to 27, "veintiocho" to 28, "veintinueve" to 29,
        "treinta" to 30, "cuarenta" to 40, "cincuenta" to 50,
        "sesenta" to 60, "setenta" to 70, "ochenta" to 80, "noventa" to 90,
        "cien" to 100, "ciento" to 100,
        "doscientos" to 200, "doscientas" to 200,
        "trescientos" to 300, "trescientas" to 300,
        "cuatrocientos" to 400, "cuatrocientas" to 400,
        "quinientos" to 500, "quinientas" to 500,
        "seiscientos" to 600, "seiscientas" to 600,
        "setecientos" to 700, "setecientas" to 700,
        "ochocientos" to 800, "ochocientas" to 800,
        "novecientos" to 900, "novecientas" to 900,
        "mil" to 1000
    )

    // ── Parser de frases ───────────────────────────────────────────────────────

    private fun parsePhrase(text: String): Int? {
        // "treinta y uno", "cuarenta y cinco"
        val yMatch = Regex("""(\w+)\s+y\s+(\w+)""").find(text)
        if (yMatch != null) {
            val tens  = WORD_MAP[yMatch.groupValues[1]]
            val units = WORD_MAP[yMatch.groupValues[2]]
            if (tens != null && units != null && tens in listOf(30,40,50,60,70,80,90)) {
                return tens + units
            }
        }

        // "dos mil", "dos mil quinientos", "mil trescientos"
        val milMatch = Regex("""(\w+)?\s*mil\s*(.*)""").find(text)
        if (milMatch != null) {
            val thousandWord = milMatch.groupValues[1].trim()
            val thousands = when {
                thousandWord.isEmpty() || thousandWord == "un" || thousandWord == "una" -> 1
                else -> WORD_MAP[thousandWord] ?: thousandWord.toIntOrNull() ?: return null
            }
            val restText = milMatch.groupValues[2].trim()
            val rest = when {
                restText.isEmpty() -> 0
                else -> restText.toIntOrNull()
                    ?: parsePhrase(restText)
                    ?: WORD_MAP[restText]
                    ?: 0
            }
            return thousands * 1000 + rest
        }

        // "ciento veinte", "doscientos treinta y uno"
        val hundreds = listOf(
            "cien","ciento","doscientos","doscientas","trescientos","trescientas",
            "cuatrocientos","cuatrocientas","quinientos","quinientas","seiscientos",
            "seiscientas","setecientos","setecientas","ochocientos","ochocientas",
            "novecientos","novecientas"
        )
        for (h in hundreds) {
            if (text.startsWith(h)) {
                val base = WORD_MAP[h] ?: continue
                val rest = text.removePrefix(h).trim()
                if (rest.isEmpty()) return base
                val restNum = rest.toIntOrNull()
                    ?: parsePhrase(rest)
                    ?: WORD_MAP[rest]
                    ?: continue
                return base + restNum
            }
        }

        // Fallback: buscar directamente en WORD_MAP
        return WORD_MAP[text.trim()]
    }
}
