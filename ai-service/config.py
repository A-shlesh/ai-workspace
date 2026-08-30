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
    spring_boot_base_url: str = "http://backend:8080"  # Part 28: ai-service -> Spring Boot internal calls

    class Config:
        env_file = ".env"

settings = Settings()