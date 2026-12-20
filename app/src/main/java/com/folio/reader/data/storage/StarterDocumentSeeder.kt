package com.folio.reader.data.storage

import com.folio.reader.data.db.DocumentDao
import com.folio.reader.data.db.FolderDao
import com.folio.reader.data.db.FolderEntity
import com.folio.reader.data.db.VaultDocumentEntity
import com.folio.reader.data.prefs.PreferencesStore
import com.folio.reader.domain.model.Folder
import com.folio.reader.domain.model.ReadingTheme
import com.folio.reader.domain.model.ReadingThemeId
import com.folio.reader.domain.model.VaultDocument
import com.folio.reader.domain.parser.LatexReflowParser

/**
 * Seeds starter_dynamics.tex strictly ONCE on initial launch when the vault is empty
 * and firstLaunchSeeded == false. Never auto-reseeds if the user later deletes everything.
 */
class StarterDocumentSeeder(
    private val folderDao: FolderDao,
    private val documentDao: DocumentDao,
    private val fileStore: VaultFileStore,
    private val preferencesStore: PreferencesStore,
) {
    suspend fun seedIfNeeded() {
        if (preferencesStore.isFirstLaunchSeeded()) return

        if (documentDao.count() == 0) {
            val now = System.currentTimeMillis()
            val starterFolder = Folder(
                id = "folder_mechanics",
                name = "Classical Mechanics",
                colorHex = "#2B5B84",
                createdAtEpochMs = now,
            )
            folderDao.upsert(FolderEntity.fromDomain(starterFolder))

            val docId = "starter_dynamics"
            val relativePath = fileStore.writeDocumentSource(
                documentId = docId,
                fileName = "starter_dynamics.tex",
                content = STARTER_DYNAMICS_TEX,
            )

            val defaultTheme = ReadingTheme(
                id = ReadingThemeId.PAPER_DAYLIGHT,
                displayName = "Paper Daylight",
                backgroundHex = "#FAF9F6",
                foregroundHex = "#1C1E21",
                accentHex = "#2B5B84",
                isDark = false,
                minContrast = 4.5f,
            )
            val parsed = LatexReflowParser.parseLatexToReflow(
                rawSource = STARTER_DYNAMICS_TEX,
                theme = defaultTheme,
            )

            val doc = VaultDocument(
                id = docId,
                title = parsed.suggestedTitle,
                folderId = starterFolder.id,
                tags = listOf("mechanics", "lagrangian", "starter"),
                relativeSourcePath = relativePath,
                isFavorite = true,
                scrollProgress = 0.0f,
                scrollOffsetPx = 0,
                sectionCount = parsed.sectionCount,
                equationCount = parsed.equationCount,
                lastOpenedAtEpochMs = now,
                updatedAtEpochMs = now,
                createdAtEpochMs = now,
            )
            documentDao.upsert(VaultDocumentEntity.fromDomain(doc))
        }

        preferencesStore.markFirstLaunchSeeded()
    }

    companion object {
        val STARTER_DYNAMICS_TEX: String =
            "\\documentclass{article}\n" +
                "\\title{Lagrangian Dynamics & Conservation}\n" +
                "\\author{Folio Study Guide}\n" +
                "\\date{Offline Edition}\n" +
                "\\definecolor{accentBlue}{HTML}{000080}\n" +
                "\\newcommand{\\lag}{\\mathcal{L}}\n" +
                "\\DeclareMathOperator{\\Tr}{Tr}\n" +
                "\\begin{document}\n" +
                "\\section{Action Principle}\n" +
                "\\label{sec:action}\n" +
                "A mechanical system with generalized coordinates \$q_i\$ evolves along stationary paths of the action functional.\n" +
                "\\begin{equation*}\n" +
                "  S[q] = \\int_{t_1}^{t_2} \\lag(q, \\dot{q}, t)\\,dt \\label{eq:action}\n" +
                "\\end{equation*}\n" +
                "From Hamilton's variational principle in \\eqref{eq:action}, the Euler-Lagrange equations follow directly.\n" +
                "\\begin{theorem}\n" +
                "\\label{thm:el}\n" +
                "If \$q(t)\$ extremizes \$S[q]\$ with fixed endpoints, then for every coordinate \$i\$ the generalized momentum rate balances the potential gradient.\n" +
                "\\end{theorem}\n" +
                "\\begin{align*}\n" +
                "  \\frac{d}{dt}\\left(\\frac{\\partial \\lag}{\\partial \\dot{q}_i}\\right) - \\frac{\\partial \\lag}{\\partial q_i} = 0\n" +
                "\\end{align*}\n" +
                "\\subsection{Symmetry & Conservation}\n" +
                "\\label{sec:symmetry}\n" +
                "As shown in \\ref{thm:el} and noted in \\cite{noether1918}, continuous symmetries yield conserved quantities.\n" +
                "\\begin{proof}\n" +
                "If \$\\lag\$ is independent of \$q_k\$, then \$\\partial \\lag / \\partial q_k = 0\$, implying \$p_k = \\partial \\lag / \\partial \\dot{q}_k\$ is constant along any solution.\n" +
                "\\end{proof}\n" +
                "\\begin{tabular}{lll}\n" +
                "\\toprule\n" +
                "Symmetry & Coordinate & Conserved Quantity \\\\\n" +
                "\\midrule\n" +
                "Time shift & t & Total Energy E \\\\\n" +
                "Translation & x & Linear Momentum p \\\\\n" +
                "Rotation & \\theta & Angular Momentum L \\\\\n" +
                "\\bottomrule\n" +
                "\\end{tabular}\n" +
                "\\subsection{Reference Integrator}\n" +
                "\\begin{lstlisting}\n" +
                "fun velocityVerlet(x: Double, v: Double, dt: Double, acc: (Double) -> Double): Pair<Double, Double> {\n" +
                "    val a0 = acc(x)\n" +
                "    val nextX = x + v * dt + 0.5 * a0 * dt * dt\n" +
                "    val nextV = v + 0.5 * (a0 + acc(nextX)) * dt\n" +
                "    return nextX to nextV\n" +
                "}\n" +
                "\\end{lstlisting}\n" +
                "\\end{document}"
    }
}
