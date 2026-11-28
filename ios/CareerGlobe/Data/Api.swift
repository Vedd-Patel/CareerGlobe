import Foundation

/// An error the API answered with: `code` is stable, `message` is for people. status 0 = offline.
struct ApiError: Error, LocalizedError {
    var status: Int, code: String, message: String
    var errorDescription: String? { message }
}

/// Build-time settings from Info.plist (set in project.yml / Local.xcconfig).
enum Config {
    private static func str(_ key: String) -> String { (Bundle.main.object(forInfoDictionaryKey: key) as? String) ?? "" }
    static var apiURL: String { let v = str("APIURL"); return (v.isEmpty ? "http://127.0.0.1:8080" : v).trimmingCharacters(in: CharacterSet(charactersIn: "/")) }
    static var webURL: String { let v = str("WebURL"); return v.isEmpty ? "http://127.0.0.1:5173" : v }
    static var mapStyleURL: String { str("MapStyleURL") }
    static var devAuth: Bool { str("DevAuth") == "YES" }
    static var firebaseKey: String { str("FirebaseAPIKey") }
    static var version: String { str("CFBundleShortVersionString") }
}

/// Typed client for the CareerGlobe API. Same rules as the web client: bearer token, JSON in and out.
final class Api {
    var tokenSource: () async -> String? = { nil }
    var deviceId = ""
    private let http: URLSession
    init() {
        let cfg = URLSessionConfiguration.default
        cfg.timeoutIntervalForRequest = 30; cfg.waitsForConnectivity = false
        http = URLSession(configuration: cfg)
    }

    func url(_ path: String, _ query: [String: Any?] = [:]) -> URL {
        var comps = URLComponents(string: Config.apiURL + path)!
        var items: [URLQueryItem] = []
        for (k, v) in query.sorted(by: { $0.key < $1.key }) {
            guard let v = v else { continue }
            if let b = v as? Bool { if b { items.append(URLQueryItem(name: k, value: "1")) }; continue }
            let s = "\(v)"
            if s.isEmpty { continue }
            items.append(URLQueryItem(name: k, value: s))
        }
        if !items.isEmpty { comps.queryItems = items }
        return comps.url!
    }

    @discardableResult
    func raw(_ method: String, _ path: String, query: [String: Any?] = [:], body: Any? = nil, form: (Data, String)? = nil, auth: Bool = true) async throws -> Data {
        var req = URLRequest(url: url(path, query))
        req.httpMethod = method
        req.setValue("application/json", forHTTPHeaderField: "Accept")
        if auth, let t = await tokenSource() { req.setValue("Bearer \(t)", forHTTPHeaderField: "Authorization") }
        if !deviceId.isEmpty { req.setValue(deviceId, forHTTPHeaderField: "X-Device-Id") }
        if let form { req.httpBody = form.0; req.setValue(form.1, forHTTPHeaderField: "Content-Type") }
        else if let body { req.httpBody = try JSONSerialization.data(withJSONObject: body); req.setValue("application/json", forHTTPHeaderField: "Content-Type") }
        let data: Data, res: URLResponse
        do { (data, res) = try await http.data(for: req) }
        catch { throw ApiError(status: 0, code: "offline", message: "You're offline or the server can't be reached.") }
        let code = (res as? HTTPURLResponse)?.statusCode ?? 0
        if !(200..<300).contains(code) {
            let o = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any]
            throw ApiError(status: code, code: o?["error"] as? String ?? "http_\(code)", message: o?["message"] as? String ?? "Something went wrong.")
        }
        return data
    }

    func get<T: Decodable>(_ path: String, _ query: [String: Any?] = [:]) async throws -> T { try decode(try await raw("GET", path, query: query)) }
    func post<T: Decodable>(_ path: String, _ body: Any? = nil, auth: Bool = true) async throws -> T { try decode(try await raw("POST", path, body: body, auth: auth)) }
    func put<T: Decodable>(_ path: String, _ body: Any? = nil) async throws -> T { try decode(try await raw("PUT", path, body: body)) }
    func patch(_ path: String, _ body: Any) async throws { try await raw("PATCH", path, body: body) }
    func delete(_ path: String, _ body: Any? = nil) async throws { try await raw("DELETE", path, body: body) }

    func upload<T: Decodable>(_ path: String, fileName: String, mime: String, data: Data, fields: [String: String] = [:]) async throws -> T {
        let boundary = "cg-\(UUID().uuidString)"
        var body = Data()
        func add(_ s: String) { body.append(Data(s.utf8)) }
        for (k, v) in fields { add("--\(boundary)\r\nContent-Disposition: form-data; name=\"\(k)\"\r\n\r\n\(v)\r\n") }
        add("--\(boundary)\r\nContent-Disposition: form-data; name=\"file\"; filename=\"\(fileName)\"\r\nContent-Type: \(mime)\r\n\r\n")
        body.append(data); add("\r\n--\(boundary)--\r\n")
        return try decode(try await raw("POST", path, form: (body, "multipart/form-data; boundary=\(boundary)")))
    }

    private func decode<T: Decodable>(_ data: Data) throws -> T {
        let src = data.isEmpty ? Data("{}".utf8) : data
        return try JSONDecoder().decode(T.self, from: src)
    }
}

struct Empty: Decodable { init(from decoder: Decoder) throws {} }
