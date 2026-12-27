"""AMAPS v2: fail-closed commercial admission kernel. No network or sending."""
from dataclasses import dataclass
from datetime import datetime, timedelta, timezone
import hashlib
import unittest

SENDER = "info@amaps-pro.ru"
CLIENT_SHA = "5cf114873430b13b925fdf82d1ba18a7bb1f97b62ff2d06a5efdc6e4c2466b55"
GATE = "ДОПУСК ПО РЕЕСТРУ — СВЕРИТЬ ВНЕШНЮЮ ОТПРАВКУ"

@dataclass(frozen=True)
class Evidence:
    case_id: str
    recipient: str
    sender: str
    kind: str
    regulation_complete: bool = False
    crm_readback: bool = False
    crm_gate: str = ""
    lawful_contact: bool = False
    civilian: bool = False
    current_demand: bool = False
    duplicate_checked: bool = False
    language_checked: bool = False
    signature_checked: bool = False
    agreement_verified: bool = False
    registration_verified: bool = False
    sanitized_verified: bool = False
    disclosure_authorized: bool = False
    client_pdf: bytes = b""

def blockers(e: Evidence, now: datetime):
    reasons = []
    if now.tzinfo is None:
        return ["missing timezone"]
    local = now.astimezone(timezone(timedelta(hours=3)))
    if local.weekday() >= 5 or not 9 <= local.hour < 16:
        reasons.append("outside commercial window")
    for field in ("regulation_complete", "crm_readback", "lawful_contact",
                  "civilian", "current_demand", "duplicate_checked",
                  "language_checked", "signature_checked"):
        if not getattr(e, field):
            reasons.append(field)
    if e.sender != SENDER: reasons.append("sender")
    if not e.case_id or not e.recipient: reasons.append("identity")
    if e.crm_gate != GATE: reasons.append("CRM gate")
    if e.kind == "buyer":
        if hashlib.sha256(e.client_pdf).hexdigest() != CLIENT_SHA:
            reasons.append("client PDF")
    elif e.kind == "executor":
        for field in ("agreement_verified", "registration_verified",
                      "sanitized_verified", "disclosure_authorized"):
            if not getattr(e, field): reasons.append(field)
    else: reasons.append("unknown recipient type")
    return reasons

class Tests(unittest.TestCase):
    def test_default_blocks(self):
        e = Evidence("case", "test@example.invalid", SENDER, "executor")
        self.assertIn("agreement_verified", blockers(e, datetime.now(timezone.utc)))
    def test_wrong_sender(self):
        e = Evidence("case", "test@example.invalid", "other@example.invalid", "buyer")
        self.assertIn("sender", blockers(e, datetime.now(timezone.utc)))
    def test_wrong_pdf(self):
        e = Evidence("case", "test@example.invalid", SENDER, "buyer")
        self.assertIn("client PDF", blockers(e, datetime.now(timezone.utc)))
    def test_weekend(self):
        e = Evidence("case", "test@example.invalid", SENDER, "buyer")
        self.assertIn("outside commercial window", blockers(e, datetime(2026,12,27,9,tzinfo=timezone.utc)))

if __name__ == "__main__":
    unittest.main()
