import sys
from ollama import Client
from web_agent import web_search

client = Client(host="http://127.0.0.1:11434")

if len(sys.argv) < 3:
    print("Usage: python chat_with_web.py MODEL \"your question\"")
    sys.exit(1)

model = sys.argv[1]
question = " ".join(sys.argv[2:])

if not question:
    print("Usage: python chat_with_web.py \"your question\"")
    sys.exit(1)

messages = [
    {
        "role": "user",
        "content": question,
    }
]

while True:
    response = client.chat(
        model=model,
        messages=messages,
        tools=[web_search],
    )

    messages.append(response.message)

    if not response.message.tool_calls:
        print(response.message.content)
        break

    for call in response.message.tool_calls:
        if call.function.name == "web_search":
            print("Searching:", call.function.arguments)

            result = web_search(
                **call.function.arguments
            )

            messages.append({
                "role": "tool",
                "tool_name": "web_search",
                "content": result,
            })
