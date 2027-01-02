FROM python:3.13-slim
WORKDIR /app
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY main.py .
COPY agrosim agrosim
USER nobody
# Equivale a Ctrl+C: el simulador espera las confirmaciones del broker antes de cerrar.
STOPSIGNAL SIGINT
ENTRYPOINT ["python", "main.py"]
