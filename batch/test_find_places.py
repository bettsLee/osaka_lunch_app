"""
장소 ID 배치(12/12) 테스트. 네트워크 없이 만든 값만 씀

실행: python3 -m unittest batch/test_find_places.py
"""
import math
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from find_places import FIELD_MASK, box, first_place_id, request_body  # noqa: E402


def meters(lat1, lng1, lat2, lng2):
    dy = (lat2 - lat1) * 111_320
    dx = (lng2 - lng1) * 111_320 * math.cos(math.radians(lat1))
    return math.hypot(dx, dy)


class BoxTest(unittest.TestCase):
    def test_좌표_둘레_100미터_사각형(self):
        lat, lng = 34.7025, 135.4959  # 오사카역 근처
        r = box(lat, lng)["rectangle"]
        self.assertAlmostEqual(meters(lat, lng, r["high"]["latitude"], lng), 100, delta=1)
        self.assertAlmostEqual(meters(lat, lng, lat, r["high"]["longitude"]), 100, delta=1)
        self.assertLess(r["low"]["latitude"], lat)
        self.assertLess(r["low"]["longitude"], lng)


class RequestTest(unittest.TestCase):
    def test_가게_이름으로_한_곳만_범위_안에서(self):
        body = request_body({"name": "가게", "lat": 34.7, "lng": 135.5})
        self.assertEqual(body["textQuery"], "가게")
        self.assertEqual(body["pageSize"], 1)
        self.assertIn("rectangle", body["locationRestriction"])

    def test_받는_칸은_장소_ID뿐(self):
        self.assertEqual(FIELD_MASK, "places.id")  # 다른 칸을 더하면 유료 SKU · 구글 콘텐츠를 받게 됨


class FirstPlaceIdTest(unittest.TestCase):
    def test_첫_번째_장소(self):
        self.assertEqual(first_place_id({"places": [{"id": "ChIJ_a"}, {"id": "ChIJ_b"}]}), "ChIJ_a")

    def test_범위_안에_없으면_None(self):
        self.assertIsNone(first_place_id({}))
        self.assertIsNone(first_place_id(None))
        self.assertIsNone(first_place_id({"places": []}))
        self.assertIsNone(first_place_id({"places": [{}]}))


if __name__ == "__main__":
    unittest.main()
