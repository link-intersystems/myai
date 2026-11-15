package com.linkintersystems.myai.adapter.thymeleaf;

import com.linkintersystems.myai.port.out.template.TemplateRenderingPort;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

public final class ThymeleafTemplateRenderingPortImplementor implements TemplateRenderingPort {

    private final ITemplateEngine templateEngine;

    public ThymeleafTemplateRenderingPortImplementor() {
        this(new StringTemplateEngine().create());
    }

    ThymeleafTemplateRenderingPortImplementor(ITemplateEngine templateEngine) {
        this.templateEngine = Objects.requireNonNull(templateEngine, "templateEngine");
    }

    @Override
    public String render(String template, Map<String, Object> variables) {
        Objects.requireNonNull(template, "template");
        Objects.requireNonNull(variables, "variables");
        return templateEngine.process(template, new Context(Locale.ROOT, variables));
    }
}
