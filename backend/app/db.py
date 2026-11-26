"""Conexão com o banco (SQLAlchemy 2).

Analogia Spring: SQLAlchemy faz o papel do JPA/Hibernate. `engine` é o
DataSource, `SessionLocal` é a fábrica de EntityManager, e `get_db` é
injetado nos endpoints com Depends (como um @Autowired por requisição).
"""
from collections.abc import Iterator

from sqlalchemy import create_engine
from sqlalchemy.orm import DeclarativeBase, Session, sessionmaker

from app.config import get_settings


class Base(DeclarativeBase):
    pass


def normalize_database_url(url: str) -> str:
    """O Railway entrega `postgresql://...`; o SQLAlchemy precisa saber o driver."""
    if url.startswith("postgres://"):
        url = "postgresql://" + url[len("postgres://"):]
    if url.startswith("postgresql://"):
        url = "postgresql+psycopg://" + url[len("postgresql://"):]
    return url


def make_engine(url: str):
    url = normalize_database_url(url)
    connect_args = {"check_same_thread": False} if url.startswith("sqlite") else {}
    return create_engine(url, pool_pre_ping=True, connect_args=connect_args)


engine = make_engine(get_settings().database_url)
SessionLocal = sessionmaker(bind=engine, autoflush=False, expire_on_commit=False)


def init_db() -> None:
    """Cria as tabelas se ainda não existirem (migração inicial, idempotente).

    O SQL equivalente está em `schema.sql` para leitura.
    """
    from app import models  # noqa: F401  (registra os modelos no Base)

    Base.metadata.create_all(bind=engine)


def get_db() -> Iterator[Session]:
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()
