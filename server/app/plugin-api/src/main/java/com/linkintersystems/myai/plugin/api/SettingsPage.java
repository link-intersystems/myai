package com.linkintersystems.myai.plugin.api;

public interface SettingsPage<C> {

    Html render(C subject, PageContext context);

    SubmitResult submit(C subject, FormData form, PageContext context);
}
