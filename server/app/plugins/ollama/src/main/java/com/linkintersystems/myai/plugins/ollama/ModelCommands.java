package com.linkintersystems.myai.plugins.ollama;

import com.linkintersystems.myai.plugin.api.CommandSite;
import java.util.List;
import java.util.Objects;

final class ModelCommands {

    private static final String HELPERS = """
            pulls="$1"
            marker_of() { printf '%s/%s' "$pulls" "${1//\\//%2F}"; }
            request() {
                exec 3<>/dev/tcp/127.0.0.1/11434 || return 1
                printf '%s %s HTTP/1.0\\r\\nHost: localhost\\r\\nContent-Type: application/json\\r\\nContent-Length: %s\\r\\n\\r\\n%s' \\
                    "$1" "$2" "${#3}" "$3" >&3
            }
            print_answer() {
                while IFS= read -r line <&3 || [ -n "$line" ]; do printf '%s\\n' "$line"; done
            }
            """;
    private static final String LIST = """
            run() {
                request GET /api/tags "" || exit 1
                IFS= read -r status <&3
                print_answer
                case "$status" in *' 200 '*) ;; *) printf '%s\\n' "$status"; exit 1 ;; esac
                for marker in "$pulls"/*; do
                    if [ -e "$marker" ]; then printf 'incomplete %s\\n' "${marker##*/}"; fi
                done
            }
            """;
    private static final String INSTALL = """
            run() {
                model="$2"
                marker=$(marker_of "$model")
                request POST /api/pull "{\\"model\\":\\"$model\\",\\"stream\\":true}" || exit 1
                result=1
                while IFS= read -r line <&3 || [ -n "$line" ]; do
                    printf '%s\\n' "$line"
                    case "$line" in
                        *'"error"'*) result=1 ;;
                        *'"digest"'*) [ -e "$marker" ] || { mkdir -p "$pulls" && : > "$marker"; } || exit 1 ;;
                        '{"status":"success"}'*) result=0 ;;
                    esac
                done
                if [ "$result" = 0 ]; then rm -f "$marker"; fi
                exit "$result"
            }
            """;
    private static final String REMOVE = """
            run() {
                model="$2"
                marker=$(marker_of "$model")
                request DELETE /api/delete "{\\"model\\":\\"$model\\"}" || exit 1
                IFS= read -r status <&3
                print_answer
                if [ -e "$marker" ]; then rm -f "$marker"; exit 0; fi
                case "$status" in *' 200 '*) exit 0 ;; esac
                printf '%s\\n' "$status"
                exit 1
            }
            """;
    private static final String IN_SERVICE = """
            run "$@"
            """;
    private static final String WITH_OWN_SERVER = """
            child=
            log=/tmp/myai-ollama-serve.log
            OLLAMA_NOPRUNE=1 ollama serve > "$log" 2>&1 & serve=$!
            stop_serve() { kill "$serve" 2>/dev/null; wait "$serve" 2>/dev/null; }
            trap 'kill "$child" 2>/dev/null; stop_serve; exit 143' TERM INT
            until (exec 3<>/dev/tcp/127.0.0.1/11434) 2>/dev/null; do
                if ! kill -0 "$serve" 2>/dev/null; then tail -n 20 "$log"; exit 1; fi
                sleep 0.5 & child=$!
                wait "$child"
            done
            run "$@" & child=$!
            wait "$child"
            status=$?
            stop_serve
            exit "$status"
            """;

    private final CommandSite site;

    ModelCommands(CommandSite site) {
        this.site = Objects.requireNonNull(site, "site");
    }

    List<String> list() {
        return command(LIST, "");
    }

    List<String> install(String model) {
        return command(INSTALL, model);
    }

    List<String> remove(String model) {
        return command(REMOVE, model);
    }

    private List<String> command(String operation, String model) {
        return List.of("bash", "-c", HELPERS + operation + runner(), "myai-models", ModelsStorage.PULLS, model);
    }

    private String runner() {
        return site == CommandSite.SERVICE ? IN_SERVICE : WITH_OWN_SERVER;
    }
}
