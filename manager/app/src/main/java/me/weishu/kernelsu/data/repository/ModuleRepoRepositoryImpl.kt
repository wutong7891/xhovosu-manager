package me.weishu.kernelsu.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.data.model.Author
import me.weishu.kernelsu.data.model.RepoModule
import me.weishu.kernelsu.data.model.RepoModuleDetail
import me.weishu.kernelsu.data.model.RepoModuleList
import me.weishu.kernelsu.data.model.RepoRelease
import me.weishu.kernelsu.data.registry.UpdateVerification

/**
 * 模块仓库：按参考布局只保留三款模块。
 *   - Ommega A端   (jjyin004-jpg)
 *   - Zygisk Next   (Dr-TSNG)
 *   - CustomMyKeymint (ITxiao6666)
 * 其余仓库内容全部移除；下载仍走 GitHub Release 资产并做大小 + SHA-256 校验。
 */
class ModuleRepoRepositoryImpl : ModuleRepoRepository {

    companion object {
        const val REGISTRY_BASE_URL = "https://modules.kernelsu.org"
        const val BUILD_ID = "xianhe-store"

        private val MODULES: List<RepoModule> = listOf(
            RepoModule(
                moduleId = "ommega-a",
                moduleName = "Ommega A端",
                authors = "jjyin004-jpg",
                authorList = listOf(Author("jjyin004-jpg", "https://github.com/jiyin004-jpg")),
                summary = "Ommega A端模块",
                tags = listOf("module"),
                metamodule = false,
                isScript = false,
                iconUrl = null,
                latestVersion = "1.8.3",
                latestVersionCode = 183,
                latestReleaseTime = "2026-12-13",
                latestReleaseEpoch = 1797160532000L,
                stars = null,
                starsRepository = null,
            ),
            RepoModule(
                moduleId = "zygisk-next",
                moduleName = "Zygisk Next",
                authors = "Dr-TSNG",
                authorList = listOf(Author("Dr-TSNG", "https://github.com/Dr-TSNG")),
                summary = "Zygisk Next",
                tags = listOf("module"),
                metamodule = false,
                isScript = false,
                iconUrl = null,
                latestVersion = "1.5.3",
                latestVersionCode = 880,
                latestReleaseTime = "2026-11-08",
                latestReleaseEpoch = 1794078731000L,
                stars = null,
                starsRepository = null,
            ),
            RepoModule(
                moduleId = "custommykeymint",
                moduleName = "CustomMyKeymint",
                authors = "ITxiao6666",
                authorList = listOf(Author("ITxiao6666", "https://github.com/ITxiao6666")),
                summary = "CustomMyKeymint",
                tags = listOf("module"),
                metamodule = false,
                isScript = false,
                iconUrl = null,
                latestVersion = "1.4.6-299-8154d0f",
                latestVersionCode = 299,
                latestReleaseTime = "2026-12-17",
                latestReleaseEpoch = 1797441624000L,
                stars = null,
                starsRepository = null,
            ),
        )

        private val RELEASES: Map<String, RepoRelease> = mapOf(
            "ommega-a" to RepoRelease(
                tag = "v1.8.3",
                name = "v1.8.3",
                version = "1.8.3",
                versionCode = 183,
                publishedAt = "2026-12-13",
                changelogHtml = null,
                zipUrl = "https://github.com/jiyin004-jpg/ommega/releases/download/v1.8.3/ommega-a-release-1.8.3.zip",
                zipName = "ommega-a-release-1.8.3.zip",
                zipSize = 9188179L,
                sha256 = "f3262c39f501f3a8aad2b156d20848564e53860d98d69b200baa93b9011db7f6",
                tagCommit = "",
                releaseUrl = "https://github.com/jiyin004-jpg/ommega/releases/tag/v1.8.3",
                attestationUrl = null,
                immutable = true,
            ),
            "zygisk-next" to RepoRelease(
                tag = "v1.5.3",
                name = "1.5.3",
                version = "1.5.3",
                versionCode = 880,
                publishedAt = "2026-11-08",
                changelogHtml = null,
                zipUrl = "https://github.com/Dr-TSNG/ZygiskNext/releases/download/v1.5.3/Zygisk-Next-1.5.3-880-22a1bf5-release.zip",
                zipName = "Zygisk-Next-1.5.3-880-22a1bf5-release.zip",
                zipSize = 6638473L,
                sha256 = "186a0a26c9fcb895af1954b42de831433c23d72d1bd0758b986069154359db67",
                tagCommit = "",
                releaseUrl = "https://github.com/Dr-TSNG/ZygiskNext/releases/tag/v1.5.3",
                attestationUrl = null,
                immutable = true,
            ),
            "custommykeymint" to RepoRelease(
                tag = "v1.4.6-299-8154d0f",
                name = "CustomMyKeymint 1.4.6 (299)",
                version = "1.4.6-299-8154d0f",
                versionCode = 299,
                publishedAt = "2026-12-17",
                changelogHtml = null,
                zipUrl = "https://github.com/ITxiao6666/CustomMyKeymint/releases/download/v1.4.6-299-8154d0f/CustomMyKeymint-1.4.6-299-8154d0f-release.zip",
                zipName = "CustomMyKeymint-1.4.6-299-8154d0f-release.zip",
                zipSize = 8159102L,
                sha256 = "153bc31fa7e96e04e9bfc6ca9a1408a352d2b829ec81b4a0878efc591bc4e72f",
                tagCommit = "",
                releaseUrl = "https://github.com/ITxiao6666/CustomMyKeymint/releases/tag/v1.4.6-299-8154d0f",
                attestationUrl = null,
                immutable = true,
            ),
        )

        private val HOMEPAGES: Map<String, String> = mapOf(
            "ommega-a" to "https://github.com/jiyin004-jpg/ommega",
            "zygisk-next" to "https://github.com/Dr-TSNG/ZygiskNext",
            "custommykeymint" to "https://github.com/ITxiao6666/CustomMyKeymint",
        )

        private val SOURCES: Map<String, String> = mapOf(
            "ommega-a" to "jiyin004-jpg/ommega",
            "zygisk-next" to "Dr-TSNG/ZygiskNext",
            "custommykeymint" to "ITxiao6666/CustomMyKeymint",
        )
    }

    override suspend fun fetchModules(): Result<RepoModuleList> = Result.success(
        RepoModuleList(
            modules = MODULES,
            buildId = BUILD_ID,
            stale = false,
            error = null,
        )
    )

    override suspend fun fetchDetail(moduleId: String): Result<RepoModuleDetail> = withContext(Dispatchers.IO) {
        runCatching {
            val module = MODULES.firstOrNull { it.moduleId == moduleId }
                ?: error("module not found: $moduleId")
            val homepage = HOMEPAGES[moduleId].orEmpty()
            RepoModuleDetail(
                module = module,
                license = null,
                homepage = homepage.takeIf { it.isNotBlank() },
                support = null,
                sourceFullName = SOURCES[moduleId].orEmpty(),
                sourceUrl = homepage,
                sourceCommit = "",
                readmeHtml = "<h3>" + module.moduleName + "</h3><p>" + module.summary + "</p>",
                readmeFailed = false,
                readmeBaseUrl = REGISTRY_BASE_URL,
                releases = listOfNotNull(RELEASES[moduleId]),
                healthStale = false,
                webUrl = homepage,
                fromCache = false,
            )
        }
    }

    override suspend fun fetchChangelogHtml(moduleId: String, tag: String?): String? = null

    override suspend fun resolveUpdate(
        moduleId: String,
        updateJsonUrl: String,
        zipUrl: String,
        versionCode: Int,
    ): UpdateVerification = UpdateVerification.Legacy

    override suspend fun fetchRegistryText(url: String): String? = null

    override fun isRegistryUrl(url: String): Boolean = false
}
