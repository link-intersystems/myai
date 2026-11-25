# myai-plugins-agent-generic

Bundled agent support `generic` ("Other client"), the fallback tried after all others: recognizes every request (GitHub Copilot CLI, Open WebUI, curl, …), has no session ID, so the core groups its requests by caller with a 30-minute idle gap, and reads the conversation with `agent-support`.
