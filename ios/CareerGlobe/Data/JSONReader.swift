import Foundation

/// Reads the API's JSON leniently: a missing or null value gives a default, so a null array never crashes the app
/// (Go sends null for an empty list).
struct D {
    private let c: KeyedDecodingContainer<AnyKey>
    init(_ decoder: Decoder) throws { c = try decoder.container(keyedBy: AnyKey.self) }
    private func k(_ s: String) -> AnyKey { AnyKey(s) }

    func s(_ key: String, _ def: String = "") -> String { (try? c.decodeIfPresent(String.self, forKey: k(key))) ?? def }
    func so(_ key: String) -> String? { (try? c.decodeIfPresent(String.self, forKey: k(key))) ?? nil }
    func i(_ key: String, _ def: Int = 0) -> Int { (try? c.decodeIfPresent(Int.self, forKey: k(key))) ?? def }
    func io(_ key: String) -> Int? { (try? c.decodeIfPresent(Int.self, forKey: k(key))) ?? nil }
    func l(_ key: String) -> Int64 { (try? c.decodeIfPresent(Int64.self, forKey: k(key))) ?? 0 }
    func lo(_ key: String) -> Int64? { (try? c.decodeIfPresent(Int64.self, forKey: k(key))) ?? nil }
    func d(_ key: String, _ def: Double = 0) -> Double { (try? c.decodeIfPresent(Double.self, forKey: k(key))) ?? def }
    func dopt(_ key: String) -> Double? { (try? c.decodeIfPresent(Double.self, forKey: k(key))) ?? nil }
    func b(_ key: String, _ def: Bool = false) -> Bool { (try? c.decodeIfPresent(Bool.self, forKey: k(key))) ?? def }
    func arr<T: Decodable>(_ key: String) -> [T] { (try? c.decodeIfPresent([T].self, forKey: k(key))) ?? [] }
    func obj<T: Decodable>(_ key: String) -> T? { (try? c.decodeIfPresent(T.self, forKey: k(key))) ?? nil }
    func dict(_ key: String) -> [String: Double] { (try? c.decodeIfPresent([String: Double].self, forKey: k(key))) ?? [:] }
}

struct AnyKey: CodingKey {
    var stringValue: String
    var intValue: Int? { nil }
    init(_ s: String) { stringValue = s }
    init?(stringValue: String) { self.stringValue = stringValue }
    init?(intValue: Int) { nil }
}
