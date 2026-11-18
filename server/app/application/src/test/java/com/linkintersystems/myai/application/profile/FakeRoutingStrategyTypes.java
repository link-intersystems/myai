package com.linkintersystems.myai.application.profile;

import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.ReferencedServices;
import com.linkintersystems.myai.plugin.api.RoutingContext;
import com.linkintersystems.myai.plugin.api.RoutingDecision;
import com.linkintersystems.myai.plugin.api.RoutingStrategy;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.TypeId;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

final class FakeRoutingStrategyTypes {

    static final String REFERENCING = "fake-referencing";
    static final String SILENT = "fake-silent";
    static final String BROKEN = "fake-broken";

    List<RoutingStrategyType> all() {
        return List.of(new Referencing(), new Silent(), new Broken());
    }

    private static class Silent implements RoutingStrategyType, SettingsPage<Settings> {

        @Override
        public TypeId id() {
            return new TypeId(SILENT);
        }

        @Override
        public String displayName() {
            return id().value();
        }

        @Override
        public Settings defaultSettings() {
            return Settings.EMPTY;
        }

        @Override
        public SettingsPage<Settings> settingsPage() {
            return this;
        }

        @Override
        public RoutingStrategy create(Settings settings, RoutingContext context) {
            return request -> new RoutingDecision.Reject(503, "fake");
        }

        @Override
        public Html render(Settings subject, PageContext context) {
            return new Html("");
        }

        @Override
        public SubmitResult submit(Settings subject, FormData form, PageContext context) {
            return new SubmitResult.Saved(subject);
        }
    }

    private static final class Referencing extends Silent implements ReferencedServices {

        @Override
        public TypeId id() {
            return new TypeId(REFERENCING);
        }

        @Override
        public Set<String> referencedServices(Settings settings) {
            return Arrays.stream(settings.get("services").orElse("").split(",")).filter(name -> !name.isBlank())
                    .collect(Collectors.toSet());
        }
    }

    private static final class Broken extends Silent implements ReferencedServices {

        @Override
        public TypeId id() {
            return new TypeId(BROKEN);
        }

        @Override
        public Set<String> referencedServices(Settings settings) {
            throw new IllegalStateException("broken plugin");
        }
    }
}
