package com.russoviller.cryogenic.game.launch

import com.google.gson.JsonArray
import com.google.gson.JsonParser
import com.russoviller.cryogenic.utils.logging.Logger
import java.io.File
import java.util.zip.ZipFile

/**
 * Minecraft 26.3+: o shader de transparência (OIT, "oit_add_transmittance.glsl") escreve numa
 * saída em array com índice de laço (`coeff[attachmentIndex][i]`). O GLSL ES só aceita índice
 * constante nessas saídas, então GPUs Mali (e outras mais rígidas) recusam o shader e o jogo fecha
 * com "Failed to load required shader programs" (S0015), em qualquer renderizador.
 *
 * A correção é um pacote de recursos local com o mesmo arquivo, só que com o laço desenrolado
 * (índices constantes, mesmo resultado). Ele é gerado a partir do arquivo do próprio jogo e só
 * entra quando esse trecho existe; versões sem o trecho não são tocadas.
 */
object ShaderCompatFix {
    private const val TAG = "ShaderCompatFix"
    const val PACK_NAME = "CryogenicShaderFix"
    private const val PACK_ID = "file/$PACK_NAME"
    private const val SHADER_PATH = "assets/minecraft/shaders/include/oit_add_transmittance.glsl"

    //sem "}" ou "]" soltos: o regex do Android (ICU) recusa e o Launcher fechava
    private val LOOP by lazy {
        Regex(
        """for\s*\(\s*int\s+attachmentIndex\s*=\s*0\s*;\s*attachmentIndex\s*<\s*OIT_COEFF_ATTACHMENT_COUNT\s*;\s*attachmentIndex\s*\+\+\s*\)\s*\{\s*""" +
            """for\s*\(\s*int\s+i\s*=\s*0\s*;\s*i\s*<\s*4\s*;\s*i\s*\+\+\s*\)\s*\{\s*""" +
            """coeff\s*\[\s*attachmentIndex\s*\]\s*\[\s*i\s*\]\s*=\s*coefficients\s*\[\s*attachmentIndex\s*\*\s*4\s*\+\s*i\s*\]\s*;\s*\}\s*\}"""
        )
    }

    /** Mesmo efeito do laço original, com índices constantes (até 8 saídas, o máximo do GL). */
    private fun unrolled(indent: String): String = (0 until 8).joinToString("\n") { a ->
        val b = a * 4
        "#if OIT_COEFF_ATTACHMENT_COUNT > $a\n" +
            "${indent}coeff[$a] = vec4(coefficients[$b], coefficients[${b + 1}], coefficients[${b + 2}], coefficients[${b + 3}]);\n" +
            "#endif"
    }

    /** Texto corrigido, ou null se o trecho não existir (versão sem o problema). */
    fun patch(original: String): String? {
        val match = LOOP.find(original) ?: return null
        val lineStart = original.lastIndexOf('\n', match.range.first) + 1
        val indent = original.substring(lineStart, match.range.first).takeWhile { it == ' ' || it == '\t' }
        val patched = original.replaceRange(match.range, "\n" + unrolled(indent) + "\n$indent")
        //nenhum índice variável pode sobrar na saída
        if (Regex("""\bcoeff\s*\[\s*[a-z_]""").containsMatchIn(patched)) return null
        return patched
    }

    /**
     * Gera/atualiza o pacote e deixa ele ativo no options.txt.
     * @return true se a correção está ativa nesta versão
     */
    fun apply(gameDir: File, clientJar: File): Boolean = runCatching {
        val packDir = File(gameDir, "resourcepacks/$PACK_NAME")
        val found = readShader(clientJar)
        val patched = found?.first?.let(::patch)
        if (found == null || patched == null) {
            //versão sem o problema (ou outra versão na mesma pasta): o pacote antigo não pode sobrescrever nada
            if (packDir.exists()) packDir.deleteRecursively()
            return false
        }
        val format = found.second
        val meta = """{"pack":{"description":"Cryogenic Launcher: shader fix for Mali and other strict GPUs","min_format":$format,"max_format":$format}}"""
        writeIfChanged(File(packDir, "pack.mcmeta"), meta)
        writeIfChanged(File(packDir, SHADER_PATH), patched)
        enableInOptions(File(gameDir, "options.txt"))
        true
    }.onFailure { Logger.warning(TAG, "Shader fix not applied", it) }.getOrDefault(false)

    /** (texto do shader, formato de pacote de recursos) do jar do jogo, ou null. */
    private fun readShader(clientJar: File): Pair<String, Int>? {
        if (!clientJar.isFile) return null
        return ZipFile(clientJar).use { zip ->
            val entry = zip.getEntry(SHADER_PATH) ?: return null
            val text = zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val versionJson = zip.getEntry("version.json")?.let { e ->
                zip.getInputStream(e).bufferedReader(Charsets.UTF_8).use { it.readText() }
            } ?: return null
            val packVersion = JsonParser.parseString(versionJson).asJsonObject.getAsJsonObject("pack_version")
                ?: return null
            text to packVersion.get("resource_major").asInt
        }
    }

    private fun writeIfChanged(file: File, text: String) {
        if (file.isFile && runCatching { file.readText() }.getOrNull() == text) return
        file.parentFile?.mkdirs()
        file.writeText(text)
    }

    /** Coloca o pacote na lista de pacotes ativos (por último = prioridade maior). */
    internal fun enableInOptions(options: File) {
        val lines = if (options.isFile) options.readLines().toMutableList() else mutableListOf()
        fun listOf(key: String): Pair<Int, JsonArray> {
            val i = lines.indexOfFirst { it.startsWith("$key:") }
            if (i < 0) return -1 to JsonArray()
            val raw = lines[i].substringAfter(':')
            val arr = runCatching { JsonParser.parseString(raw).asJsonArray }.getOrNull() ?: JsonArray()
            return i to arr
        }
        var changed = false
        val (packsAt, packs) = listOf("resourcePacks")
        if (packs.none { it.isJsonPrimitive && it.asString == PACK_ID }) {
            if (packs.size() == 0) packs.add("vanilla")
            packs.add(PACK_ID)
            val line = "resourcePacks:$packs"
            if (packsAt >= 0) lines[packsAt] = line else lines.add(line)
            changed = true
        }
        val (badAt, bad) = listOf("incompatibleResourcePacks")
        if (badAt >= 0) {
            val kept = JsonArray().also { out -> bad.forEach { if (!(it.isJsonPrimitive && it.asString == PACK_ID)) out.add(it) } }
            if (kept.size() != bad.size()) {
                lines[badAt] = "incompatibleResourcePacks:$kept"
                changed = true
            }
        }
        if (changed) {
            options.parentFile?.mkdirs()
            options.writeText(lines.joinToString("\n"))
        }
    }
}
