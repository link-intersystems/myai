# 04 LLM profiles page and storage

Status: ready-for-agent

Spec: [../spec.md](../spec.md), "Feature switch", "LLM profile", "Editing" (device-conflict warning only), "UI" (page and edit form), "Design"; [prototype](../prototype/profile-ui-prototype.html) variant A

## What

This ticket adds `domain/profile` (`LlmProfileId`, `LlmProfileName`, `LlmProfile`, `LlmProfiles` with the feature switch and the optional active id), `LlmProfileRepositoryPort` (JSON file, `PortMock`) and `LlmProfilesPort`. It also adds the `/profiles` page with the nav entry after Routing: the table, inline edit form, add, remove (with confirm) and the feature switch (on by default). `LlmProfileWarnings` gives the device-conflict warning only, shown live in the form and as ⚠ on the row. Removing an LLM service or routing strategy removes it from every profile. No switching yet: the state column and Switch button come with ticket 05.

## Acceptance criteria

- [ ] Admins create, edit and remove profiles (unique name, max 64 characters; the profile may be empty; services managed or external; routing strategy optional with "none (router rejects every request)").
- [ ] Non-admins see the table read-only; with the feature off they get no nav entry, and admins see only the switch.
- [ ] "<A> and <B> share <device>" appears for two managed members with a shared LLM device; it never blocks saving.
- [ ] Removing a member service or strategy removes it from the profile.
- [ ] Profiles survive an app restart.
- [ ] Domain and application component tests; a boot test for admin CRUD and non-admin read-only; READMEs (`server/app/README.md` pages, new module packages) updated.
