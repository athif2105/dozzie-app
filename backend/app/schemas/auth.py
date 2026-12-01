from pydantic import BaseModel


class GoogleSignInRequest(BaseModel):
    id_token: str
    nonce: str


class AuthResponse(BaseModel):
    access_token: str
    refresh_token: str
    token_type: str = "Bearer"
    expires_at: int     # Unix timestamp in milliseconds — matches System.currentTimeMillis() on Android
    user_id: str
    display_name: str
    email: str
    photo_url: str | None = None


class RefreshRequest(BaseModel):
    refresh_token: str


class RefreshResponse(BaseModel):
    access_token: str
    refresh_token: str
    token_type: str = "Bearer"
    expires_at: int     # Unix timestamp in milliseconds
