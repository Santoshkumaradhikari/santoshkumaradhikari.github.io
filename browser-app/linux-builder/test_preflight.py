import unittest
from preflight import checks


class HostTests(unittest.TestCase):
    spec = ['Linux','x86_64',1000,100 * 1024**3,8_000_000_000,(2,41,0),(26,13,1),(11,28,11)]

    def test_minimum(self):
        self.assertTrue(all(checks(*self.spec).values()))

    def test_limits(self):
        for index, value in [(0,'Darwin'),(1,'arm64'),(2,0),(3,self.spec[3]-1),(4,self.spec[4]-1),
                             (5,(2,40,9)),(6,(26,13,0)),(6,(27,0,0)),(7,()),(7,(11,28,10))]:
            with self.subTest(index=index, value=value):
                spec = self.spec.copy()
                spec[index] = value
                self.assertEqual(list(checks(*spec).values()).count(False), 1)


if __name__ == '__main__':
    unittest.main()
