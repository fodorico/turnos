from functools import lru_cache
from typing import Literal

from pydantic import Field, SecretStr
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """Application settings, read from environment variables or a local `.env` file."""

    # Empty variables (as copied from .env.example) mean "use the default".
    model_config = SettingsConfigDict(env_file=".env", extra="ignore", env_ignore_empty=True)

    database_url: str = "postgresql+asyncpg://app:app@localhost:5432/app"

    cors_origins: list[str] = ["http://localhost:8000"]

    # Where customers open the booking web, which this server also serves; links sent to them
    # (manage a booking, pay the deposit, the waitlist) start with it.
    public_web_url: str = "http://localhost:8000"
    # Where the payment provider can reach this API to report a payment.
    public_api_url: str = "http://localhost:8000"

    session_cookie_name: str = "turnos_session"
    session_ttl_hours: int = Field(default=24 * 7, gt=0)
    # Browsers accept Secure cookies on http://localhost, so this only needs turning off for
    # clients that don't (e.g. the test client on http://test).
    cookie_secure: bool = True

    # After this many wrong passwords for one email within the window, logging in to it is refused
    # until the oldest of them is past the window; 0 turns the limit off.
    login_max_failures: int = Field(default=5, ge=0)
    login_window_minutes: int = Field(default=15, gt=0)

    # At most this many online bookings and waitlist sign-ups from one address within the window,
    # against bots and floods; 0 turns the limit off. Kept in memory, per server process.
    public_bookings_per_window: int = Field(default=30, ge=0)
    public_bookings_window_minutes: int = Field(default=10, gt=0)

    # Who charges the deposits. "mock" charges nothing: its checkout page is this app's own, with
    # an approve and a reject button. "mercadopago" needs the business's credentials.
    payment_provider: Literal["mock", "mercadopago"] = "mock"
    mercadopago_access_token: SecretStr | None = None
    mercadopago_webhook_secret: SecretStr | None = None


@lru_cache
def get_settings() -> Settings:
    return Settings()
