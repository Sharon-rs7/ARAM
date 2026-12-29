FROM python:3.10-slim

WORKDIR /app

# Ensure transformers uses PyTorch backend and never imports TensorFlow/Keras 3
ENV USE_TF=0 \
    TRANSFORMERS_NO_TF=1 \
    USE_TORCH=1 \
    EMBEDDINGS_PRELOAD=false

# Install system dependencies for OpenCV and ffmpeg
RUN apt-get update && apt-get install -y --no-install-recommends \
    ffmpeg \
    libsm6 \
    libxext6 \
    libgl1 \
    libglib2.0-0 \
    build-essential \
    curl \
    && rm -rf /var/lib/apt/lists/*

COPY requirements.txt .
RUN pip install --no-cache-dir --extra-index-url https://download.pytorch.org/whl/cpu "torch==2.5.1+cpu" "torchvision==0.20.1+cpu" \
    && printf "torch==2.5.1+cpu\ntorchvision==0.20.1+cpu\n" > /tmp/cpu-constraints.txt \
    && pip install --no-cache-dir -c /tmp/cpu-constraints.txt -r requirements.txt \
    && rm -f /tmp/cpu-constraints.txt

# Copy application and models
COPY . .
RUN useradd -m aram && chown -R aram:aram /app
USER aram

EXPOSE 8000

HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
  CMD curl -f http://localhost:8000/health || exit 1

CMD ["sh", "-c", "exec uvicorn app.main:app --host 0.0.0.0 --port ${PORT:-8000}"]
