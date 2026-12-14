"""Read and cache Sofascore JSON using a single browser session."""

import hashlib
import json
import sys
import time
from contextlib import ExitStack
from pathlib import Path
from tempfile import NamedTemporaryFile
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import Request, urlopen


BASE_URL = "https://www.sofascore.com/api/v1"
TRANSIENT_BROWSER_ERRORS = (
    "ERR_CONNECTION_RESET", "ERR_INTERNET_DISCONNECTED", "ERR_NAME_NOT_RESOLVED",
    "ERR_NETWORK_CHANGED", "ERR_TIMED_OUT",
)


class SofascoreError(RuntimeError):
    pass


def write_json(path, payload):
    path.parent.mkdir(parents=True, exist_ok=True)
    with NamedTemporaryFile(mode="w", encoding="utf-8", dir=path.parent, delete=False) as file:
        temp = Path(file.name)
    try:
        temp.write_text(json.dumps(payload, ensure_ascii=False, allow_nan=False) + "\n", encoding="utf-8")
        temp.replace(path)
    finally:
        temp.unlink(missing_ok=True)


class SofascoreClient:
    def __init__(self, cache, base_url, interval, cache_age, cache_only, transport, channel):
        self.cache = cache
        self.base_url = base_url.rstrip("/")
        self.interval = interval
        self.cache_age = cache_age
        self.cache_only = cache_only
        self.transport = transport
        self.channel = channel
        self.resources = ExitStack()
        self.page = None
        self.last_request = float("-inf")
        self.requests = 0
        self.cache_hits = 0
        self.missing = []

    def __enter__(self):
        return self

    def __exit__(self, *exc):
        return self.resources.__exit__(*exc)

    def _browser(self):
        try:
            from playwright.sync_api import Error, sync_playwright
        except ImportError as exc:
            raise SofascoreError("Browser transport requires playwright. Run: python3 -m pip install playwright") from exc
        try:
            browser = self.resources.enter_context(sync_playwright()).chromium.launch(
                channel=self.channel, headless=True
            )
        except Error as exc:
            raise SofascoreError(f"Could not launch {self.channel}: {exc.message}") from exc
        self.resources.callback(browser.close)
        return browser.new_page()

    def _request(self, url):
        if self.transport == "http":
            request = Request(url, headers={"Accept": "application/json", "User-Agent": "oopfp-sofascore/1.0"})
            try:
                with urlopen(request, timeout=20) as response:
                    return response.status, response.read()
            except HTTPError as exc:
                with exc:
                    return exc.code, b""
        if self.page is None:
            self.page = self._browser()
        from playwright.sync_api import Error, TimeoutError as BrowserTimeout
        try:
            response = self.page.goto(url, wait_until="domcontentloaded", timeout=20_000)
        except BrowserTimeout as exc:
            raise TimeoutError(f"Browser timeout for {url}") from exc
        except Error as exc:
            if any(code in exc.message for code in TRANSIENT_BROWSER_ERRORS):
                raise TimeoutError(f"Temporary browser network error for {url}: {exc.message}") from exc
            raise SofascoreError(f"Browser request failed for {url}: {exc.message}") from exc
        if response is None:
            raise SofascoreError(f"No browser response for {url}")
        return response.status, response.body() if response.ok else b""

    def get(self, path, params=None, *, optional=False):
        url = self.base_url + path
        if params:
            url += "?" + urlencode(params)
        key = hashlib.sha256(url.encode()).hexdigest()
        cache_file = self.cache / key[:2] / f"{key}.json"
        if cache_file.is_file() and (
            self.cache_only or time.time() - cache_file.stat().st_mtime < self.cache_age
        ):
            try:
                cached = json.loads(cache_file.read_text(encoding="utf-8"))
                if cached["url"] == url and (
                    isinstance(cached["body"], dict) or (optional and cached["body"] is None)
                ):
                    self.cache_hits += 1
                    if cached["body"] is None:
                        self.missing.append(path)
                    return cached["body"]
            except (KeyError, TypeError, ValueError, OSError):
                print(f"Ignoring unreadable cache entry for {path}", file=sys.stderr)
        if self.cache_only:
            raise SofascoreError(f"Missing cached response for {url}")

        for attempt in range(3):
            time.sleep(max(0, self.interval - (time.monotonic() - self.last_request)))
            self.last_request = time.monotonic()
            self.requests += 1
            try:
                status, body = self._request(url)
            except (URLError, TimeoutError) as exc:
                if attempt == 2:
                    raise SofascoreError(f"Request failed for {url}: {exc}") from exc
            else:
                if status == 404 and optional:
                    self.missing.append(path)
                    payload = None
                    break
                if status == 200:
                    try:
                        payload = json.loads(body)
                    except ValueError as exc:
                        raise SofascoreError(f"Expected JSON at {url}") from exc
                    if not isinstance(payload, dict) or "error" in payload:
                        raise SofascoreError(f"Unexpected API response at {url}")
                    break
                if status not in (500, 502, 503, 504) or attempt == 2:
                    raise SofascoreError(f"HTTP {status} for {url}")
            time.sleep(2 ** attempt)
        write_json(cache_file, {"url": url, "body": payload})
        return payload
