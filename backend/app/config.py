"""Configuração lida de variáveis de ambiente.

Analogia Spring: é o equivalente a um @ConfigurationProperties lendo o
application.properties. O pydantic-settings lê as variáveis de ambiente
(ou um arquivo .env local) e valida os tipos.
"""
from functools import lru_cache

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", extra="ignore")

    anthropic_api_key: str = ""
    anthropic_model: str = "claude-haiku-5-5"
    database_url: str = "sqlite:///./local.db"
    ai_daily_limit_per_device: int = 20
    # Device id pode ser forjado, então também limitamos por IP e um teto global
    ai_daily_limit_per_ip: int = 60
    ai_daily_limit_global: int = 1000
    reviews_writes_per_minute: int = 10
    # Por quanto tempo uma resposta de IA para a mesma série/idioma fica em cache
    ai_cache_ttl_seconds: int = 60 * 60 * 24


@lru_cache
def get_settings() -> Settings:
    return Settings()
