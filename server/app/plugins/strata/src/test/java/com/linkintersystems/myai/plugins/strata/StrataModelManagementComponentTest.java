package com.linkintersystems.myai.plugins.strata;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.CommandSite;
import com.linkintersystems.myai.plugin.api.InstalledModel;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.plugin.api.ModelManagement;
import com.linkintersystems.myai.plugin.api.ModelProgress;
import com.linkintersystems.myai.plugin.api.Settings;
import java.util.List;
import org.junit.jupiter.api.Test;

class StrataModelManagementComponentTest {

    private final ManagedLlmServiceType type = (ManagedLlmServiceType) new StrataPlugin().llmServiceTypes().getFirst();
    private final ModelManagement models = (ModelManagement) type;
    private final Settings settings = type.defaultSettings();
    private final LlmServiceConfig config = new LlmServiceConfig("s1", "Strata", settings, List.of());

    @Test
    void keepsItsModelsInTheDataDirectory() {
        assertThat(models.storagePath()).isEqualTo("/data");
    }

    @Test
    void listsTheRunConfigsAndModelFoldersWithThePythonOfTheImage() {
        List<String> command = models.listCommand(config, CommandSite.TASK_CONTAINER);

        assertThat(command.subList(0, 2)).containsExactly("/opt/strata/terminal/python/bin/python3", "-c");
        assertThat(command.get(2)).contains("/data/install/strata-*.json").contains("/data/Strata-data");
        assertThat(models.listCommand(config, CommandSite.SERVICE)).isEqualTo(command);
    }

    @Test
    void namesListedTagsByTheirCatalogKeyAndKeepsUnknownTags() {
        List<InstalledModel> installed = models.installedModels("""
                iq3_s\t80000000000\ttrue
                swift-iq2_xs\t1024\tfalse
                newfamily-sq-1\t2048\ttrue
                broken line
                """);

        assertThat(installed).containsExactly(new InstalledModel("qwen/IQ3_S", 80_000_000_000L, true),
                new InstalledModel("swift/IQ2_XS", 1024, false), new InstalledModel("newfamily-sq-1", 2048, true));
    }

    @Test
    void installsWithStratasInstallerWithoutStartingIt() {
        assertThat(models.installCommand(config, CommandSite.TASK_CONTAINER, "swift/IQ3_S")).containsExactly("env",
                "STRATA_CONTROL_INSTALL=1", "STRATA_INSTALL_DIR=/data/install", "PYTHONPATH=/opt/strata/terminal",
                "PYTHONNOUSERSITE=1", "/opt/strata/terminal/python/bin/python3", "/opt/strata/terminal/setup.py", "--yes",
                "--no-start", "--family", "swift", "--model", "IQ3_S", "--data-dir", "/data/Strata-data");
        assertThat(models.installCommand(config, CommandSite.SERVICE, "IQ3_S")).doesNotContain("--family")
                .containsSubsequence("--model", "IQ3_S");
    }

    @Test
    void removesTheFilesOfOneTagOnly() {
        List<String> command = models.removeCommand(config, CommandSite.SERVICE, "swift/IQ3_S");

        assertThat(command.getLast()).isEqualTo("swift-iq3_s");
        assertThat(command.get(2)).contains("packs").contains("/data/install/strata-").doesNotContain("mtp");
        assertThat(models.removeCommand(config, CommandSite.SERVICE, "qwen/IQ3_S").getLast()).isEqualTo("iq3_s");
        assertThat(models.removeCommand(config, CommandSite.SERVICE, "newfamily-sq-1").getLast()).isEqualTo("newfamily-sq-1");
    }

    @Test
    void readsTheProgressOfStepsAndDownloads() {
        assertThat(models.installProgress("=== Step 3: Python packages ===")).contains(new ModelProgress(2 / 7.0, "step 3: Python packages"));
        assertThat(models.installProgress("  Qwen3.8-IQ3_S-00001-of-00002.gguf: 12.5 / 40.0 GB (31%)"))
                .contains(new ModelProgress((4 + 0.31) / 7, "Qwen3.8-IQ3_S-00001-of-00002.gguf: 12.5 / 40.0 GB"));
        assertThat(models.installProgress("preparing the pack")).isEmpty();
    }

    @Test
    void checksModelNamesAndSuggestsTheCatalog() {
        assertThat(models.invalidModelName("qwen/IQ3_S")).isEmpty();
        assertThat(models.invalidModelName("qwen/IQ3 S")).contains("A Strata model is family/size as Strata names them, e.g. qwen/IQ3_S");
        assertThat(models.suggestedModels(config)).contains("qwen/IQ3_S", "swift/IQ2_XS");
    }

    @Test
    void neverRemovesTheSelectedModel() {
        assertThat(models.selectedModel(config)).contains("qwen/IQ3_S");
    }
}
