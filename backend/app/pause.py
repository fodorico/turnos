"""A pause of online bookings with an end date opens them again by itself."""

from datetime import datetime
from zoneinfo import ZoneInfo

from app.models import Business


def refresh_pause(business: Business, at: datetime) -> bool:
    """Ends a pause whose last day has passed in the business's time zone; True when it did,
    so the caller saves it."""
    until = business.online_paused_until
    if until is None or at.astimezone(ZoneInfo(business.timezone)).date() <= until:
        return False
    business.online_paused = False
    business.online_paused_until = None
    return True
