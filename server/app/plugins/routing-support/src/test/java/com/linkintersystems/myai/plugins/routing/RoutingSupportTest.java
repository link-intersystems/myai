package com.linkintersystems.myai.plugins.routing;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.ModelReference;
import com.linkintersystems.myai.plugin.api.RoutingTarget;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RoutingSupportTest {

    @Test
    void readsFilledRowsAndSkipsEmptyAndDeletedOnes() {
        FormData form = new FormData(Map.of("route-0-name", List.of(" fast "), "route-0-model", List.of("qwen3"),
                "route-1-name", List.of("old"), "route-1-delete", List.of("on"), "route-2-name", List.of(""),
                "route-3-name", List.of("coding")));

        assertThat(new FormRows("route-", List.of("name", "model")).rows(form))
                .containsExactly(Map.of("name", "fast", "model", "qwen3"), Map.of("name", "coding", "model", ""));
    }

    @Test
    void writesAndReadsRouteTables() {
        RouteTable table = new RouteTable();
        List<Map<String, String>> routes = List.of(Map.of("name", "fast", "service", "s1"));

        assertThat(table.read(table.write(routes))).isEqualTo(routes);
        assertThat(table.read("")).isEmpty();
    }

    @Test
    void collectsTheChosenServicesOfRoutesAndOtherSettingsOnce() {
        RouteServices services = new RouteServices(List.of(Map.of("name", "a", "service", "s1"), Map.of("name", "b", "service", ""),
                Map.of("name", "c"), Map.of("name", "d", "service", "s2")));

        assertThat(services.with(List.of("s1", " ", "s3"))).containsExactlyInAnyOrder("s1", "s2", "s3");
    }

    @Test
    void collectsTheModelsOfRoutesWithAServiceAndAModel() {
        RouteServices services = new RouteServices(List.of(Map.of("service", "s1", "model", " m1 "),
                Map.of("service", "s2", "model", ""), Map.of("model", "m3")));

        assertThat(services.models(List.of(new ModelReference("s4", "m4"), new ModelReference(" ", "m5"))))
                .containsExactlyInAnyOrder(new ModelReference("s1", "m1"), new ModelReference("s4", "m4"));
    }

    @Test
    void marksRoutesToServicesThatNoLongerExistAndAddsAnEmptyRow() {
        List<RoutingTarget> services = List.of(new RoutingTarget("s1", "Ollama", "ollama-rocm", true));

        List<RouteRow> rows = new RouteRows(List.of("name", "service")).forPage(
                List.of(Map.of("name", "a", "service", "s1"), Map.of("name", "b", "service", "gone")), services);

        assertThat(rows).extracting(RouteRow::brokenService).containsExactly(false, true, false);
        assertThat(rows.getLast().get("name")).isEmpty();
    }
}
