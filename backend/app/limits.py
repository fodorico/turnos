"""Limits on how often one address can do something, kept in memory for this process."""

from collections import deque


class RateLimiter:
    """At most `limit` hits per key within `window` seconds; older hits fall out."""

    def __init__(self) -> None:
        self._hits: dict[str, deque[float]] = {}

    def allow(self, key: str, limit: int, window: float, at: float) -> bool:
        """Counts a hit for `key` at `at` (seconds) when there is room; False when there isn't."""
        if limit <= 0:
            return True
        hits = self._hits.setdefault(key, deque())
        while hits and hits[0] <= at - window:
            hits.popleft()
        if len(hits) >= limit:
            return False
        hits.append(at)
        # Keys that went quiet don't pile up.
        if len(self._hits) > 10_000:
            self._hits = {k: v for k, v in self._hits.items() if v and v[-1] > at - window}
        return True
