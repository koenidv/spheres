package de.koenidv.spheres

import de.koenidv.spheres.ui.sheets.AssistantTarget
import kotlin.test.Test
import kotlin.test.assertEquals

class AssistantSetupTest {
    private val url = "https://us-central1-friendly-spheres.cloudfunctions.net/mcp"

    @Test
    fun openClawStoresTokenAndKeepsTheVariableUnexpanded() {
        assertEquals(
            """printf '\nSPHERES_MCP_TOKEN=sph_abc\n' >> ~/.openclaw/.env && openclaw mcp set spheres """ +
                """'{"url":"$url","transport":"streamable-http",""" +
                """"headers":{"Authorization":"Bearer ${'$'}{SPHERES_MCP_TOKEN}"}}'""",
            AssistantTarget.OPENCLAW.setupCommand("sph_abc")
        )
    }

    @Test
    fun claudeCodeReplacesAnEarlierServer() {
        assertEquals(
            "claude mcp remove --scope user spheres >/dev/null 2>&1; claude mcp add --scope user --transport http " +
                "spheres $url --header 'Authorization: Bearer sph_abc'",
            AssistantTarget.CLAUDE_CODE.setupCommand("sph_abc")
        )
    }

    @Test
    fun codexReplacesAnEarlierServer() {
        assertEquals(
            """codex mcp remove spheres >/dev/null 2>&1; printf '\n[mcp_servers.spheres]\nurl = "$url"\n""" +
                """http_headers = { Authorization = "Bearer sph_abc" }\n' >> ~/.codex/config.toml""",
            AssistantTarget.CODEX.setupCommand("sph_abc")
        )
    }
}
