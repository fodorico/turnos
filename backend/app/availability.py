"""Which start times a resource can take on a given day.

Pure functions on plain values, so the rules are tested without a database; the API feeds them
the resource's hours, its time off and its active bookings."""

import hashlib
from collections.abc import Iterable, Sequence
from dataclasses import dataclass
from datetime import UTC, date, datetime, time, timedelta
from zoneinfo import ZoneInfo


@dataclass(frozen=True)
class Window:
    """When, in a business's local time, start times may fall: not before `earliest` (now plus
    the notice it asks for) and on or before `last_day`."""

    earliest: datetime
    last_day: date


def day_bounds(day: date, tz: ZoneInfo) -> tuple[datetime, datetime]:
    """The day's start and end in UTC (the local midnights around it)."""
    start = datetime.combine(day, time(), tzinfo=tz)
    end = datetime.combine(day + timedelta(days=1), time(), tzinfo=tz)
    return start.astimezone(UTC), end.astimezone(UTC)


def _overlaps(start: datetime, end: datetime, busy: Sequence[tuple[datetime, datetime]]) -> bool:
    return any(start < busy_end and busy_start < end for busy_start, busy_end in busy)


def free_starts(
    day: date,
    tz: ZoneInfo,
    hours: Iterable[tuple[time, time]],
    busy: Sequence[tuple[datetime, datetime]],
    duration: timedelta,
    step: timedelta,
    window: Window,
    extra: timedelta = timedelta(),
    before: timedelta = timedelta(),
    fixed: Sequence[time] = (),
) -> list[datetime]:
    """Start times (in UTC, sorted) on `day` for a booking of `duration`.

    A start falls every `step` from the start of each working range, the whole booking fits in
    that range, it with its `extra` time after and its `before` time ahead doesn't overlap
    anything `busy` (bookings, time off, closures) and it's inside `window`. The extra time may
    run past the range's end. With `fixed` times, only those start, where they fit.
    """
    if day > window.last_day:
        return []
    starts: set[datetime] = set()
    for range_start, range_end in hours:
        # Ranges are wall-clock times; stepping in UTC keeps lengths exact across a DST change.
        start = datetime.combine(day, range_start, tzinfo=tz).astimezone(UTC)
        end = datetime.combine(day, range_end, tzinfo=tz).astimezone(UTC)
        candidates: Iterable[datetime]
        if fixed:
            candidates = [
                datetime.combine(day, clock, tzinfo=tz).astimezone(UTC)
                for clock in fixed
                if range_start <= clock
            ]
        else:
            candidates = _steps(start, end, step)
        for current in candidates:
            if current + duration > end:
                continue
            blocked = current + duration + extra
            if current >= window.earliest and not _overlaps(current - before, blocked, busy):
                starts.add(current)
    return sorted(starts)


def _steps(start: datetime, end: datetime, step: timedelta) -> list[datetime]:
    found: list[datetime] = []
    current = start
    while current < end:
        found.append(current)
        current += step
    return found


def touches(
    slot: datetime,
    length: timedelta,
    edges: Iterable[datetime],
) -> bool:
    """Whether a booking at `slot` taking `length` starts or ends right at one of the `edges`
    (another booking's end or start, or a stretch of hours' start or end)."""
    end = slot + length
    return any(slot == edge or end == edge for edge in edges)


def look_busy(seed: str, percent: int) -> bool:
    """Whether a free time hides to look busier: the same times every time, about `percent` of
    them."""
    if percent <= 0:
        return False
    digest = hashlib.sha256(seed.encode()).digest()
    return int.from_bytes(digest[:2]) % 100 < percent
