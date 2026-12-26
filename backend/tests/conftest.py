import os
from collections.abc import AsyncIterator, Iterator
from contextlib import ExitStack
from pathlib import Path
from typing import Any

import pytest
from alembic import command
from alembic.config import Config
from httpx import ASGITransport, AsyncClient
from sqlalchemy import text
from sqlalchemy.ext.asyncio import AsyncEngine

from app.config import Settings
from app.db import Base, create_engine
from app.main import create_app

BACKEND_DIR = Path(__file__).resolve().parent.parent


@pytest.fixture(scope="session")
def database_url() -> Iterator[str]:
    """A migrated, empty PostgreSQL: TEST_DATABASE_URL when set (its tables are emptied, so
    point it at a database just for tests), otherwise a throwaway container."""
    with ExitStack() as stack:
        url = os.environ.get("TEST_DATABASE_URL")
        if not url:
            from testcontainers.community.postgres import PostgresContainer

            postgres = stack.enter_context(PostgresContainer("postgres:18", driver="asyncpg"))
            url = postgres.get_connection_url()
        config = Config(str(BACKEND_DIR / "alembic.ini"))
        config.set_main_option("script_location", str(BACKEND_DIR / "alembic"))
        config.set_main_option("sqlalchemy.url", url)
        command.upgrade(config, "head")
        yield url


@pytest.fixture(scope="session")
async def engine(database_url: str) -> AsyncIterator[AsyncEngine]:
    engine = create_engine(database_url)
    yield engine
    await engine.dispose()


@pytest.fixture
async def clean_tables(engine: AsyncEngine) -> None:
    tables = ", ".join(table.name for table in Base.metadata.sorted_tables)
    async with engine.begin() as connection:
        await connection.execute(text(f"TRUNCATE {tables} RESTART IDENTITY CASCADE"))


def settings_for(database_url: str, **overrides: Any) -> Settings:
    # The test client talks plain http://test, so the session cookie can't be Secure.
    return Settings(_env_file=None, database_url=database_url, cookie_secure=False, **overrides)


@pytest.fixture
async def client(database_url: str, clean_tables: None) -> AsyncIterator[AsyncClient]:
    app = create_app(settings_for(database_url))
    async with (
        app.router.lifespan_context(app),
        AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as http_client,
    ):
        yield http_client


@pytest.fixture
async def other_client(client: AsyncClient) -> AsyncIterator[AsyncClient]:
    """A second browser on the same app, with its own cookies."""
    async with AsyncClient(transport=client._transport, base_url="http://test") as http_client:
        yield http_client


PASSWORD = "correct horse battery"
