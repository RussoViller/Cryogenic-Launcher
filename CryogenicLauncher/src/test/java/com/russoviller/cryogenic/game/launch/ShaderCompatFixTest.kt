package com.russoviller.cryogenic.game.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ShaderCompatFixTest {
    @get:Rule val tmp = TemporaryFolder()

    private val sample = """
        layout(location = 0) out vec4 coeff[OIT_COEFF_ATTACHMENT_COUNT];
        void addTransmittance(float t) {
            float coefficients[OIT_COEFF_COUNT];
            for (int attachmentIndex = 0; attachmentIndex < OIT_COEFF_ATTACHMENT_COUNT; attachmentIndex++) {
                for (int i = 0; i < 4; i++) {
                    coeff[attachmentIndex][i] = coefficients[attachmentIndex * 4 + i];
                }
            }
        }
    """.trimIndent()

    @Test
    fun patchUnrollsLoop() {
        val out = ShaderCompatFix.patch(sample)
        assertNotNull(out)
        assertFalse(out!!.contains("coeff[attachmentIndex]"))
        assertTrue(out.contains("#if OIT_COEFF_ATTACHMENT_COUNT > 1"))
        assertTrue(out.contains("coeff[1] = vec4(coefficients[4], coefficients[5], coefficients[6], coefficients[7]);"))
        assertNull(ShaderCompatFix.patch("void main() {}"))
    }

    @Test
    fun realShader() {
        val dir = System.getProperty("cryo.previewDir") ?: return
        val input = File(dir, "oit_in.glsl").takeIf { it.isFile } ?: return
        val out = ShaderCompatFix.patch(input.readText())
        assertNotNull(out)
        File(dir, "oit_out.glsl").writeText(out!!)
    }

    @Test
    fun optionsList() {
        val f = tmp.newFile("options.txt")
        f.writeText("version:4556\nresourcePacks:[\"vanilla\",\"fabric\"]\nincompatibleResourcePacks:[\"file/CryogenicShaderFix\"]\nlang:pt_br")
        ShaderCompatFix.enableInOptions(f)
        val lines = f.readLines()
        assertEquals("resourcePacks:[\"vanilla\",\"fabric\",\"file/CryogenicShaderFix\"]", lines[1])
        assertEquals("incompatibleResourcePacks:[]", lines[2])
        assertEquals("lang:pt_br", lines[3])
        val before = f.readText()
        ShaderCompatFix.enableInOptions(f)
        assertEquals(before, f.readText())

        val empty = File(tmp.root, "none.txt")
        ShaderCompatFix.enableInOptions(empty)
        assertEquals("resourcePacks:[\"vanilla\",\"file/CryogenicShaderFix\"]", empty.readText())
    }
}
