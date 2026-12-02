from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env")

    # PostgreSQL connection string — set in .env
    DATABASE_URL: str

    # Secret for signing Dozzie access tokens — set in .env
    JWT_SECRET: str
    JWT_ALGORITHM: str = "HS256"

    # Access token expires after 15 minutes; refresh token after 30 days
    ACCESS_TOKEN_EXPIRE_MINUTES: int = 15
    REFRESH_TOKEN_EXPIRE_DAYS: int = 30

    # Google OAuth 2.0 Web Client ID — set in .env
    GOOGLE_CLIENT_ID: str

    # ILMU (YTL AI Labs) — set in .env
    ILMU_API_KEY: str
    ILMU_BASE_URL: str
    ILMU_VISION_MODEL: str = "ilmu-glm-5.3-flash"
    ILMU_CHAT_MODEL: str = "ilmu-glm-5.3-flash"
    ILMU_REASONING_EFFORT: str = "low"

    DEBUG_SAVE_IMAGES: bool = False


# Single shared instance used throughout the app
settings = Settings()
