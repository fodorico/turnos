from app.limits import RateLimiter


def test_hits_fall_out_of_the_window() -> None:
    limiter = RateLimiter()
    assert limiter.allow("a", 2, 60, 0)
    assert limiter.allow("a", 2, 60, 10)
    assert not limiter.allow("a", 2, 60, 20)
    assert limiter.allow("b", 2, 60, 20)
    # At 60 the first hit is past the window, so there's room again.
    assert limiter.allow("a", 2, 60, 60)
    assert limiter.allow("a", 0, 60, 61)
