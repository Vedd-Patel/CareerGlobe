"""Cleaning what comes back: cities, work mode, salary, description HTML.

City aliases live here until the admin-editable city_aliases table arrives
(Phase 2). Keep this list small: unknown cities still pass through as-is.
"""

import html
import re
from html.parser import HTMLParser

MAX_DESCRIPTION_CHARS = 20_000

# lowercase alias -> canonical name
CITY_ALIASES = {
    "bengaluru": "Bengaluru", "bangalore": "Bengaluru", "blr": "Bengaluru",
    "gurugram": "Gurugram", "gurgaon": "Gurugram",
    "mumbai": "Mumbai", "bombay": "Mumbai", "navi mumbai": "Navi Mumbai", "thane": "Thane",
    "delhi": "Delhi", "new delhi": "Delhi",
    "noida": "Noida", "greater noida": "Greater Noida",
    "hyderabad": "Hyderabad", "secunderabad": "Hyderabad",
    "chennai": "Chennai", "madras": "Chennai",
    "kolkata": "Kolkata", "calcutta": "Kolkata",
    "pune": "Pune", "ahmedabad": "Ahmedabad", "jaipur": "Jaipur",
    "kochi": "Kochi", "cochin": "Kochi",
    "thiruvananthapuram": "Thiruvananthapuram", "trivandrum": "Thiruvananthapuram",
    "coimbatore": "Coimbatore", "indore": "Indore", "chandigarh": "Chandigarh",
    "mohali": "Mohali", "lucknow": "Lucknow", "bhubaneswar": "Bhubaneswar",
    "nagpur": "Nagpur", "vadodara": "Vadodara", "baroda": "Vadodara", "surat": "Surat",
    "mysuru": "Mysuru", "mysore": "Mysuru", "mangaluru": "Mangaluru", "mangalore": "Mangaluru",
    "visakhapatnam": "Visakhapatnam", "vizag": "Visakhapatnam", "goa": "Goa",
    "bangaluru": "Bengaluru", "banglore": "Bengaluru", "bhubaneshwar": "Bhubaneswar",
    "calicut": "Kozhikode", "kozhikode": "Kozhikode", "trichy": "Tiruchirappalli",
    "rajamundry": "Rajahmundry", "rajahmundry": "Rajahmundry",
}
# Longest first, so "new delhi" wins over "delhi" and "navi mumbai" over "mumbai".
CITY_RE = _CITY_RE = re.compile(
    r"\b(" + "|".join(re.escape(a) for a in sorted(CITY_ALIASES, key=len, reverse=True)) + r")\b",
    re.IGNORECASE,
)
# Location strings that are not a city.
NOT_A_CITY = {
    "india", "in", "ind", "remote", "multiple", "multiple locations", "pan india", "anywhere", "hybrid",
    "onsite", "on-site", "work from home", "wfh", "registered office", "",
    # countries and regions
    "us", "usa", "united states", "uk", "united kingdom", "europe", "eu", "emea", "apac",
    "global", "globally", "worldwide", "canada", "germany", "france", "uae", "australia",
    # states on their own, and filler that job boards put in a location field
    "uttar pradesh", "maharashtra", "haryana", "karnataka", "telangana", "rajasthan", "gujarat", "tamil nadu",
    "andhra pradesh", "kerala", "odisha", "chhattisgarh", "sikkim", "punjab", "bihar", "assam", "jharkhand",
    "west bengal", "madhya pradesh", "uttarakhand", "himachal pradesh", "mh", "ka", "gj", "tn", "up", "dl",
    "na", "n/a", "virtual", "onshore", "offshore", "offsite", "xxxxx", "0000", ".", "field", "latam",
}
# A location that names only a state ("Karnataka", "KA", "GJ"): kept as the state's name, so the map
# can put the job at the company's office in that state instead of at its headquarters.
STATE_NAMES = {
    s.lower(): s for s in (
        "Andhra Pradesh", "Assam", "Bihar", "Chhattisgarh", "Gujarat", "Haryana", "Himachal Pradesh", "Jharkhand",
        "Karnataka", "Kerala", "Madhya Pradesh", "Maharashtra", "Odisha", "Punjab", "Rajasthan", "Tamil Nadu",
        "Telangana", "Uttar Pradesh", "Uttarakhand", "West Bengal",
    )
}
STATE_CODES = {"ka": "Karnataka", "mh": "Maharashtra", "gj": "Gujarat", "tn": "Tamil Nadu", "tg": "Telangana",
               "hr": "Haryana", "wb": "West Bengal", "kl": "Kerala", "rj": "Rajasthan"}
# "Hybrid in Santa Clara, CA", "Remote - Bengaluru", "Onsite: Pune"
_MODE_PREFIX = re.compile(r"^\s*(hybrid|remote|on-?site|in[- ]office|wfh)\s*(in\b|[-–:])\s*", re.IGNORECASE)


def _place(text: str) -> str:
    """The place in a location part: "Bhopal RO" -> Bhopal, "INDIA - ASSAM - GUWAHATI" -> GUWAHATI,
    and "" for plot numbers, remote and the like."""
    t = re.sub(r"\s+RO$", "", text.strip(), flags=re.IGNORECASE)
    t = re.sub(r"^india\b\s*", "", t, flags=re.IGNORECASE)
    t = re.split(r"\s*[-–>:]\s*", t)[-1].strip() if re.match(r"(?i)india\b", text.strip()) else t
    if not t or t[0].isdigit() or re.search(r"(?i)\b(plot no|remote|offsite|offshore)\b", t):
        return ""
    return t.title() if t.isupper() else t  # "GUWAHATI" -> "Guwahati"


def cities_from(locations: list[str]) -> list[str]:
    """Known Indian cities found anywhere in the strings; otherwise the first
    comma part of each string if it looks like a place, or a state's name when
    that is all there is. Never guesses one city for "India" or "Multiple locations"."""
    found: list[str] = []
    for loc in locations:
        if not loc:
            continue
        loc = loc.replace("_", " ")  # "Pune_RD, MH, IN"
        hits = [CITY_ALIASES[m.lower()] for m in _CITY_RE.findall(loc)]
        if not hits:
            first = _place(re.split(r"[,(]", _MODE_PREFIX.sub("", loc), maxsplit=1)[0])
            low = first.lower()
            if low in STATE_NAMES or low in STATE_CODES:
                hits = [STATE_NAMES.get(low) or STATE_CODES[low]]
            elif first and low not in NOT_A_CITY and not low.startswith(("remote", "anywhere")):
                hits = [first]
        for city in hits:
            if city not in found:
                found.append(city)
    return found


INDIAN_STATES = (
    "andhra pradesh|arunachal pradesh|assam|bihar|chhattisgarh|goa|gujarat|haryana|himachal pradesh|jharkhand|"
    "karnataka|kerala|madhya pradesh|maharashtra|manipur|meghalaya|mizoram|nagaland|odisha|orissa|punjab|rajasthan|"
    "sikkim|tamil nadu|telangana|tripura|uttar pradesh|uttarakhand|west bengal|delhi ncr|ncr|jammu|kashmir|puducherry"
)
_INDIA_RE = re.compile(rf"\b(india|indian|{INDIAN_STATES})\b|,\s*(IN|IND)\s*$|\b(KA|MH|TN|TS|TG|UP|DL|HR|GJ|WB|KL|RJ|AP)\s*,\s*IN\b",
                       re.IGNORECASE)
_FOREIGN_RE = re.compile(
    r"\b(united states|usa|u\.s\.|us|united kingdom|uk|england|london|ireland|dublin|germany|berlin|munich|france|paris|"
    r"netherlands|amsterdam|spain|madrid|barcelona|italy|poland|warsaw|portugal|lisbon|sweden|stockholm|switzerland|zurich|"
    r"canada|toronto|vancouver|mexico|brazil|sao paulo|argentina|australia|sydney|melbourne|new zealand|singapore|"
    r"malaysia|kuala lumpur|indonesia|jakarta|philippines|manila|vietnam|thailand|bangkok|japan|tokyo|china|shanghai|"
    r"beijing|hong kong|taiwan|korea|seoul|uae|dubai|abu dhabi|saudi|riyadh|qatar|doha|israel|tel aviv|egypt|cairo|"
    r"nigeria|lagos|kenya|nairobi|south africa|turkey|istanbul|pakistan|karachi|lahore|bangladesh|dhaka|sri lanka|colombo|"
    r"nepal|kathmandu|emea|apac|latam|americas|europe|new york|san francisco|seattle|austin|boston|chicago|"
    r"california|texas|washington|atlanta|denver|remote - us|us remote|remote us)\b",
    re.IGNORECASE)


def in_india(locations: list[str]) -> bool | None:
    """True if any location is in India, False if all named locations are clearly
    elsewhere, None when it cannot tell (e.g. "Remote", "Multiple locations")."""
    texts = [t for t in locations if t and t.strip()]
    if not texts:
        return None
    if any(_INDIA_RE.search(t) or _CITY_RE.search(t.replace("_", " ")) for t in texts):
        return True
    if all(_FOREIGN_RE.search(t) for t in texts):
        return False
    return None


def work_mode_from(texts: list[str]) -> str | None:
    joined = " ".join(t for t in texts if t).lower()
    if "hybrid" in joined:
        return "hybrid"
    if "remote" in joined or "work from home" in joined:
        return "remote"
    return None


# Outside this range an "annual INR" figure is a data-entry error (e.g. a monthly
# AED salary labelled INR), so it is dropped rather than corrected.
MIN_ANNUAL_INR = 60_000
MAX_ANNUAL_INR = 100_000_000


def annual_inr(low, high, currency: str | None, period: str | None) -> tuple[int | None, int | None]:
    """Salary as annual INR, only when the posting states it in INR per year or
    per month. Anything else (other currency, hourly, missing, implausible) is
    left empty."""
    if (currency or "").upper() != "INR" or period not in ("year", "month"):
        return None, None
    factor = 12 if period == "month" else 1

    def conv(v):
        try:
            v = float(v)
        except (TypeError, ValueError):
            return None
        return int(round(v * factor)) if v > 0 else None

    lo, hi = conv(low), conv(high)
    if lo and hi and lo > hi:
        lo, hi = hi, lo
    if any(v is not None and not MIN_ANNUAL_INR <= v <= MAX_ANNUAL_INR for v in (lo, hi)):
        return None, None
    return lo, hi


_ALLOWED = {"p", "br", "ul", "ol", "li", "strong", "b", "em", "i", "u",
            "h1", "h2", "h3", "h4", "h5", "h6", "a", "blockquote"}
_RENAME: dict[str, str] = {}
# A div holding only inline content becomes <p>; one wrapping paragraphs,
# headings or lists gets no tag (renaming it too would nest <p><p>).
_WRAPPERS = {"div", "section", "article"}
_HAS_BLOCK = re.compile(r"<(p|h[1-6]|ul|ol|li|blockquote)>")
_DROP_WITH_CONTENT = {"script", "style", "iframe", "noscript", "svg", "object", "embed", "template"}
_VOID = {"br"}


class _Sanitizer(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.out: list[str] = []
        self._skip = 0
        self._wrappers: list[int] = []  # len(out) where each open div started

    def handle_starttag(self, tag, attrs):
        if tag in _DROP_WITH_CONTENT:
            self._skip += 1
            return
        if self._skip:
            return
        if tag in _WRAPPERS:
            self._wrappers.append(len(self.out))
            return
        tag = _RENAME.get(tag, tag)
        if tag not in _ALLOWED:
            return
        if tag == "a":
            href = dict(attrs).get("href") or ""
            if href.startswith(("http://", "https://", "mailto:")):
                self.out.append(f'<a href="{html.escape(href, quote=True)}" rel="nofollow noopener">')
            else:
                self.out.append("<a>")
        else:
            self.out.append(f"<{tag}>")

    def handle_startendtag(self, tag, attrs):
        if not self._skip and _RENAME.get(tag, tag) in _VOID:
            self.out.append("<br>")

    def handle_endtag(self, tag):
        if tag in _DROP_WITH_CONTENT:
            self._skip = max(0, self._skip - 1)
            return
        if self._skip:
            return
        if tag in _WRAPPERS:
            if self._wrappers:
                start = self._wrappers.pop()
                inner = "".join(self.out[start:])
                if inner.strip() and not _HAS_BLOCK.search(inner):
                    self.out[start:] = ["<p>", inner, "</p>"]
            return
        tag = _RENAME.get(tag, tag)
        if tag in _ALLOWED and tag not in _VOID:
            self.out.append(f"</{tag}>")

    def handle_data(self, data):
        if not self._skip:
            self.out.append(html.escape(data, quote=False))


def clean_html(raw: str | None) -> str | None:
    """Strip scripts, styles and attributes; keep basic formatting; cap length."""
    if not raw:
        return None
    s = _Sanitizer()
    s.feed(raw)
    s.close()
    out = "".join(s.out)
    out = re.sub(r"<p>(\s|&nbsp;|<br>)*</p>", "", out)
    out = re.sub(r"(<br>\s*){3,}", "<br><br>", out)
    out = re.sub(r"^(\s|<br>)+|(\s|<br>)+$", "", out)
    out = re.sub(r"(<br>\s*)+</p>", "</p>", out)
    out = re.sub(r"\n{3,}", "\n\n", out).strip()
    if len(out) > MAX_DESCRIPTION_CHARS:
        cut = out[:MAX_DESCRIPTION_CHARS]
        # Never end inside a tag or an entity.
        lt, amp = cut.rfind("<"), cut.rfind("&")
        if lt > cut.rfind(">"):
            cut = cut[:lt]
        if amp > cut.rfind(";"):
            cut = cut[:amp]
        out = cut
    return out or None
