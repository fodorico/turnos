from datetime import UTC, date, datetime, time, timedelta
from zoneinfo import ZoneInfo

from app.availability import Window, free_starts

TZ = ZoneInfo("America/Argentina/Buenos_Aires")
DAY = date(2027, 3, 1)
FAR = Window(earliest=datetime(2000, 1, 1, tzinfo=UTC), last_day=date(2100, 1, 1))


def local(hour: int, minute: int = 0, day: date = DAY) -> datetime:
    return datetime.combine(day, time(hour, minute), tzinfo=TZ).astimezone(UTC)


def starts(**kwargs: object) -> list[datetime]:
    args: dict[str, object] = {
        "day": DAY,
        "tz": TZ,
        "hours": [(time(9), time(12))],
        "busy": [],
        "duration": timedelta(minutes=60),
        "step": timedelta(minutes=30),
        "window": FAR,
    } | kwargs
    return free_starts(**args)  # type: ignore[arg-type]


def test_starts_every_step_while_the_booking_fits() -> None:
    assert starts() == [local(9), local(9, 30), local(10), local(10, 30), local(11)]


def test_a_busy_stretch_takes_out_every_start_that_overlaps_it() -> None:
    assert starts(busy=[(local(10), local(10, 30))]) == [local(9), local(10, 30), local(11)]


def test_touching_a_busy_stretch_is_not_overlapping() -> None:
    assert starts(busy=[(local(8), local(9)), (local(11), local(12))]) == [
        local(9),
        local(9, 30),
        local(10),
    ]


def test_several_ranges_in_a_day() -> None:
    hours = [(time(9), time(10)), (time(15), time(16, 30))]
    assert starts(hours=hours) == [local(9), local(15), local(15, 30)]


def test_nothing_before_the_notice_or_after_the_last_day() -> None:
    window = Window(earliest=local(10, 15), last_day=DAY)
    assert starts(window=window) == [local(10, 30), local(11)]
    assert starts(window=Window(earliest=FAR.earliest, last_day=DAY - timedelta(days=1))) == []


def test_no_hours_no_starts() -> None:
    assert starts(hours=[]) == []
