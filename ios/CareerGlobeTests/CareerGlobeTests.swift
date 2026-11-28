import XCTest
@testable import CareerGlobe

final class ClusteringTests: XCTestCase {
    private func p(_ k: String, _ x: CGFloat, _ y: CGFloat, open: Int = 1, matches: Int = 0) -> ClusterPoint { ClusterPoint(key: k, x: x, y: y, open: open, matches: matches) }

    func testNearbyPinsShareOneBubbleLedByTheBestPin() {
        let g = clusterPoints([p("a", 0, 0, open: 3), p("b", 10, 10, open: 5, matches: 2), p("c", 400, 400)], radius: 46)
        XCTAssertEqual(g.count, 2); XCTAssertEqual(g[0].seed, "b"); XCTAssertEqual(Set(g[0].members), ["a", "b"])
    }
    func testPinsFarApartStaySeparate() { XCTAssertEqual(clusterPoints([p("a", 0, 0), p("b", 100, 0), p("c", 0, 100)], radius: 46).count, 3) }
    func testSameInputGivesSameLeaders() {
        let pts = [p("x", 0, 0, open: 2), p("y", 5, 5, open: 2), p("z", 8, 1, open: 2)]
        XCTAssertEqual(clusterPoints(pts, radius: 46), clusterPoints(pts.reversed(), radius: 46))
    }
    func testCompactNumbers() { XCTAssertEqual(compact(950), "950"); XCTAssertEqual(compact(1240), "1.2k"); XCTAssertEqual(compact(2000), "2k"); XCTAssertEqual(compact(12400), "12k") }
}

final class FormatTests: XCTestCase {
    func testSalary() {
        XCTAssertEqual(salary(1_800_000, 2_400_000), "₹18–24 LPA"); XCTAssertEqual(salary(1_500_000, nil), "From ₹15 LPA"); XCTAssertEqual(salary(nil, nil), "")
    }
    func testYears() { XCTAssertEqual(yearsLabel(0, 1), "Fresher"); XCTAssertEqual(yearsLabel(2, 4), "2–4 yrs"); XCTAssertEqual(yearsLabel(3, nil), "3+ yrs"); XCTAssertEqual(yearsLabel(nil, nil), "") }
    func testEmploymentAndWorkMode() { XCTAssertEqual(employmentLabel("intern"), "Internship"); XCTAssertEqual(employmentLabel("x"), ""); XCTAssertEqual(workMode("hybrid"), "Hybrid") }
    func testDistance() { XCTAssertEqual(km(0.4), "400 m"); XCTAssertEqual(km(3.26), "3.3 km"); XCTAssertEqual(km(42.4), "42 km") }
}

final class ModelTests: XCTestCase {
    func testNullArraysAndMissingFieldsDoNotCrash() throws {
        let json = #"{"job_id": 7, "title": "Engineer", "cities": null, "score": 82, "salary_min": null}"#.data(using: .utf8)!
        let m = try JSONDecoder().decode(MatchCard.self, from: json)
        XCTAssertEqual(m.jobId, 7); XCTAssertEqual(m.cities, []); XCTAssertEqual(m.score, 82); XCTAssertNil(m.salaryMin); XCTAssertFalse(m.saved)
    }
    func testFiltersBecomeQueryParameters() {
        var f = Filters(); f.employment = ["intern", "full_time"]; f.exp = "1-3"; f.minSalaryLpa = 10
        let q = f.jobTypeQuery()
        XCTAssertEqual(q["employment"] as? String, "intern,full_time"); XCTAssertEqual(q["exp_min"] as? String, "1"); XCTAssertEqual(q["exp_max"] as? String, "3"); XCTAssertEqual(q["min_salary"] as? String, "1000000")
        XCTAssertEqual(f.activeCount, 3)
    }
}

final class MapStyleTests: XCTestCase {
    func testParsesColours() {
        XCTAssertEqual(MapStyles.parseColor("#000")![2], 0, accuracy: 1e-9); XCTAssertEqual(MapStyles.parseColor("#ffffff")![2], 1, accuracy: 1e-9)
        XCTAssertEqual(MapStyles.parseColor("hsl(0, 0%, 50%)")![2], 0.5, accuracy: 1e-9); XCTAssertNotNil(MapStyles.parseColor("rgba(60,60,60,0.8)"))
    }
    func testLiftingMakesBlackLighterAndKeepsAlpha() {
        let c = MapStyles.parseColor(MapStyles.liftColor("rgba(0,0,0,0.5)"))!
        XCTAssertGreaterThan(c[2], 0.15); XCTAssertEqual(c[3], 0.5, accuracy: 1e-9)
        XCTAssertEqual(MapStyles.liftColor("not-a-colour"), "not-a-colour")
    }
    func testWaterAndLabelsGetFixedColours() {
        let style: [String: Any] = ["layers": [["id": "water", "type": "fill", "paint": ["fill-color": "rgb(27,27,29)"]], ["id": "place_city", "type": "symbol", "paint": ["text-color": "rgb(101,101,101)"]]]]
        let layers = MapStyles.liftStyle(style)["layers"] as! [[String: Any]]
        XCTAssertEqual((layers[0]["paint"] as! [String: Any])["fill-color"] as? String, "#1f6fb8")
        XCTAssertEqual((layers[1]["paint"] as! [String: Any])["text-color"] as? String, "#ffffff")
    }
}
