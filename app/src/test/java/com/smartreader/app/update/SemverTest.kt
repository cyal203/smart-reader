package com.smartreader.app.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SemverTest {

    @Test
    fun `versao mais nova e detectada`() {
        assertTrue(UpdateChecker.isNewer("1.1.0", "1.0.0"))
        assertTrue(UpdateChecker.isNewer("2.0.0", "1.9.9"))
        assertTrue(UpdateChecker.isNewer("1.0.1", "1.0.0"))
        assertTrue(UpdateChecker.isNewer("1.10.0", "1.9.0"))
    }

    @Test
    fun `mesma versao nao e atualizacao`() {
        assertFalse(UpdateChecker.isNewer("1.0.0", "1.0.0"))
        assertFalse(UpdateChecker.isNewer("1.0", "1.0.0"))
    }

    @Test
    fun `versao antiga nao e atualizacao`() {
        assertFalse(UpdateChecker.isNewer("0.9.0", "1.0.0"))
        assertFalse(UpdateChecker.isNewer("1.0.0", "2.1.0"))
    }

    @Test
    fun `tags com sufixo nao quebram a comparacao`() {
        // componentes não numéricos viram 0 sem quebrar
        assertTrue(UpdateChecker.isNewer("1.0.1-beta", "1.0.0"))
        assertTrue(UpdateChecker.isNewer("1.1.0-rc2", "1.0.9"))
        assertFalse(UpdateChecker.isNewer("1.0.0-beta", "1.0.0"))
    }

    @Test
    fun `strings vazias nao lancam excecao`() {
        assertFalse(UpdateChecker.isNewer("", "1.0.0"))
        assertFalse(UpdateChecker.isNewer("1.0.0", ""))
    }
}
