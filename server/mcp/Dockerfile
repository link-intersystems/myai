FROM python:3.12-slim

WORKDIR /app

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY searxng_mcp.py web_agent.py chat_with_web.py ./

EXPOSE 8000

CMD ["uvicorn", "searxng_mcp:app", "--host", "0.0.0.0", "--port", "8000"]
