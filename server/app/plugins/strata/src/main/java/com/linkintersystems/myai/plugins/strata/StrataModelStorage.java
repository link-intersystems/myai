package com.linkintersystems.myai.plugins.strata;

import com.linkintersystems.myai.plugin.api.InstalledModel;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

final class StrataModelStorage {

    static final String PATH = "/data";
    private static final String PYTHON = "/opt/strata/terminal/python/bin/python3";
    private static final String SETUP = "/opt/strata/terminal/setup.py";
    private static final String MODELS = "/data/Strata-data";
    private static final String FIELDS = "\t";
    private static final int FIELD_COUNT = 3;
    private static final String LIST = """
            import glob, json, os
            root = '/data/Strata-data'
            def size(path):
                total = 0
                for folder, _, files in os.walk(path):
                    for name in files:
                        try:
                            total += os.lstat(os.path.join(folder, name)).st_blocks * 512
                        except OSError:
                            pass
                return total
            def named_paths(value):
                if isinstance(value, str):
                    return [value] if value.startswith('/data/') else []
                if isinstance(value, dict):
                    return [p for v in value.values() for p in named_paths(v)]
                if isinstance(value, list):
                    return [p for v in value for p in named_paths(v)]
                return []
            folders = {}
            if os.path.isdir(root + '/models'):
                for name in os.listdir(root + '/models'):
                    if os.path.isdir(os.path.join(root, 'models', name)):
                        folders[name.lower()] = os.path.join(root, 'models', name)
            configs = {}
            for config in glob.glob('/data/install/strata-*.json'):
                configs[os.path.basename(config)[len('strata-'):-len('.json')].lower()] = config
            for tag in sorted(set(folders) | set(configs)):
                folder = folders.get(tag)
                complete = tag in configs and folder is not None
                if tag in configs:
                    try:
                        with open(configs[tag]) as stream:
                            complete = complete and all(os.path.exists(p) for p in named_paths(json.load(stream)))
                    except (OSError, ValueError):
                        complete = False
                if folder is not None:
                    complete = complete and not any('.part' in name for name in os.listdir(folder))
                used = (size(folder) if folder else 0) + size(os.path.join(root, 'packs', tag))
                print(tag + '\\t' + str(used) + '\\t' + str(complete).lower())
            """;
    private static final String REMOVE = """
            import glob, os, shutil, sys
            tag = sys.argv[1].lower()
            root = '/data/Strata-data'
            if os.path.isdir(root + '/models'):
                for name in os.listdir(root + '/models'):
                    if name.lower() == tag and os.path.isdir(os.path.join(root, 'models', name)):
                        shutil.rmtree(os.path.join(root, 'models', name))
            shutil.rmtree(os.path.join(root, 'packs', tag), ignore_errors=True)
            for leftover in glob.glob('/data/install/strata-' + tag + '.*'):
                os.remove(leftover)
            """;

    private final StrataModelNames names;

    StrataModelStorage(StrataModelNames names) {
        this.names = Objects.requireNonNull(names, "names");
    }

    List<String> listCommand() {
        return List.of(PYTHON, "-c", LIST);
    }

    List<InstalledModel> installedModels(String listOutput) {
        return listOutput.lines().map(line -> line.split(FIELDS)).filter(fields -> fields.length == FIELD_COUNT)
                .flatMap(fields -> installedModel(fields).stream()).toList();
    }

    List<String> installCommand(StrataModel model) {
        List<String> family = model.family().map(name -> List.of("--family", name)).orElse(List.of());
        return Stream.of(
                List.of("env", "STRATA_CONTROL_INSTALL=1", "STRATA_INSTALL_DIR=/data/install",
                        "PYTHONPATH=/opt/strata/terminal", "PYTHONNOUSERSITE=1", PYTHON, SETUP, "--yes", "--no-start"),
                family, List.of("--model", model.size(), "--data-dir", MODELS)).flatMap(List::stream).toList();
    }

    List<String> removeCommand(String model) {
        return List.of(PYTHON, "-c", REMOVE, names.tagOf(model).value());
    }

    private Optional<InstalledModel> installedModel(String[] fields) {
        try {
            return Optional.of(new InstalledModel(names.nameOf(new StrataTag(fields[0])), Long.parseLong(fields[1]),
                    Boolean.parseBoolean(fields[2])));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
