import logging
import time
from collections import deque
from threading import Lock

log = logging.getLogger('smartdesk.ai.audit')

class ServiceLimiter:
    """Process-local sliding window, shared by all authenticated callers."""
    def __init__(self, limit=120, window=60, clock=time.monotonic):
        if not 1 <= limit <= 10000: raise ValueError('Invalid rate limit')
        self.limit, self.window, self.clock = limit, window, clock
        self.events, self.lock = deque(), Lock()
    def admit(self):
        with self.lock:
            now = self.clock()
            while self.events and self.events[0] <= now-self.window:
                self.events.popleft()
            if len(self.events) >= self.limit: return False
            self.events.append(now)
            return True
