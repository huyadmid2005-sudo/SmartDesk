import os
from dataclasses import dataclass

@dataclass(frozen=True)
class Settings:
    service_token: str

    @classmethod
    def from_env(cls):
        token = os.environ.get('AI_SERVICE_TOKEN', '')
        if len(token) < 32:
            raise RuntimeError('AI_SERVICE_TOKEN must contain at least 32 characters')
        return cls(service_token=token)
