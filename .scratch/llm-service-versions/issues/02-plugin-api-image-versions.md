# What does an LLM service type tell the core about its image versions?

Type: grilling
Status: open
Blocked by: 01
Parent: [LLM service image versions](../map.md)

## Question

What is the plugin-api contract by which an LLM service type decides the following, while the core fetches the tags (ADR 0002)?

- the variant of an image tag, e.g. `-rocm` vs plain;
- the order of versions within a variant;
- whether a tag is floating, e.g. `latest`;
- which image the service is currently set to.
