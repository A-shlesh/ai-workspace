from pydantic_settings import BaseSettings

class Settings(BaseSettings):
    gemini_api_key: str = ""
    qdrant_url: str = "http://qdrant:6333"
    qdrant_collection: str = "documents"
    embedding_dim: int = 3072
    minio_endpoint: str = ""
    minio_access_key: str = ""
    minio_secret_key: str = ""
    minio_bucket: str = ""
    minio_secure: bool = False

    class Config:
        env_file = ".env"

settings = Settings()