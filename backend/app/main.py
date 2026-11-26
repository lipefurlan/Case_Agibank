"""Ponto de entrada da API (equivale à classe @SpringBootApplication)."""
from contextlib import asynccontextmanager

from fastapi import FastAPI

from app.db import init_db
from app.routers import ai, reviews


@asynccontextmanager
async def lifespan(app: FastAPI):
    init_db()  # cria a tabela reviews se não existir
    yield


app = FastAPI(
    title="Agibank Case – Backend",
    version="1.0.0",
    description="IA ('Vale a pena assistir?', séries parecidas) e reviews anônimas.",
    lifespan=lifespan,
)

app.include_router(ai.router)
app.include_router(reviews.router)


@app.get("/health", tags=["infra"])
def health() -> dict:
    return {"status": "ok"}
