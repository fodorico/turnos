import logging
from collections.abc import AsyncIterator
from contextlib import AsyncExitStack, asynccontextmanager

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from fastapi.middleware.gzip import GZipMiddleware
from fastapi.routing import APIRoute
from starlette.types import ASGIApp, Receive, Scope, Send

from app.api import (
    activity,
    auth,
    bookings,
    business,
    campaigns,
    cash,
    club,
    customers,
    days,
    expenses,
    flows,
    frontdesk,
    growth,
    health,
    insights,
    notifications,
    payments,
    pricing,
    products,
    public,
    resources,
    sales,
    services,
    storefront,
    team,
    todos,
    toolbox,
    visitor,
    web,
)
from app.config import Settings, get_settings
from app.db import create_engine, create_session_factory
from app.limits import RateLimiter
from app.payments import payment_provider


def _operation_id(route: APIRoute) -> str:
    return route.name


class MethodOverride:
    """A POST with `X-HTTP-Method-Override: PATCH` is handled as a PATCH: Android's built-in HTTP
    client can't send PATCH. Only PATCH can be asked for this way."""

    def __init__(self, app: ASGIApp) -> None:
        self.app = app

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        if scope["type"] == "http" and scope["method"] == "POST":
            for name, value in scope["headers"]:
                if name == b"x-http-method-override" and value.upper() == b"PATCH":
                    scope = {**scope, "method": "PATCH"}
                    break
        await self.app(scope, receive, send)


def create_app(settings: Settings | None = None) -> FastAPI:
    settings = settings or get_settings()

    @asynccontextmanager
    async def lifespan(app: FastAPI) -> AsyncIterator[None]:
        async with AsyncExitStack() as stack:
            engine = create_engine(settings.database_url)
            stack.push_async_callback(engine.dispose)
            app.state.settings = settings
            app.state.session_factory = create_session_factory(engine)
            app.state.payments = payment_provider(settings)
            app.state.booking_limiter = RateLimiter()
            yield

    app = FastAPI(
        title="Turnos API",
        version="0.1.0",
        lifespan=lifespan,
        # Operation IDs become the generated client's function names (e.g. getHealth).
        generate_unique_id_function=_operation_id,
    )
    app.add_middleware(
        CORSMiddleware,
        allow_origins=settings.cors_origins,
        allow_methods=["GET", "POST", "PUT", "PATCH", "DELETE"],
        allow_headers=["Content-Type", "Authorization"],
        allow_credentials=True,
    )
    app.add_middleware(MethodOverride)
    # Text over about a kilobyte goes compressed: the script is several times smaller.
    app.add_middleware(GZipMiddleware, minimum_size=1000)
    for module in (
        health,
        auth,
        toolbox,
        flows,
        growth,
        business,
        resources,
        services,
        bookings,
        days,
        todos,
        customers,
        notifications,
        insights,
        sales,
        cash,
        expenses,
        activity,
        pricing,
        products,
        campaigns,
        team,
        frontdesk,
        club,
        visitor,
        storefront,
        public,
        payments,
    ):
        app.include_router(module.router)
    # The booking web last, so its /{slug} page never hides an API route.
    app.mount("/static", web.static_files, name="static")
    app.include_router(web.router)
    return app


logging.basicConfig(level=logging.INFO)
app = create_app()
