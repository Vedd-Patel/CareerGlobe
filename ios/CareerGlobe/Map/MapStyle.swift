import Foundation

// The light map is OpenFreeMap's positron style. Its dark style is nearly black, so it is fetched and every
// fill, line and background colour is lifted into a warm grey-brown (the same treatment as the web app, see
// web/src/lib/map/style.ts). Water, parks, buildings and each road class get fixed colours so they read apart
// at a glance, and labels are bright with a dark outline.

enum MapStyleSource: Equatable { case url(URL), file(URL) }

enum MapStyles {
    static let light = URL(string: "https://tiles.openfreemap.org/styles/positron")!
    static let dark = URL(string: "https://tiles.openfreemap.org/styles/dark")!
    private static let colorKeys: Set<String> = ["background-color", "fill-color", "fill-outline-color", "line-color", "fill-extrusion-color", "circle-color", "text-halo-color"]

    static let darkPaint: [String: [String: String]] = [
        "background": ["background-color": "#2e2b28"], "landuse_residential": ["fill-color": "#35312d"], "landcover_wood": ["fill-color": "#35493a"],
        "landuse_park": ["fill-color": "#3b5640"], "water": ["fill-color": "#1f6fb8"], "waterway": ["line-color": "#3d8fd6"], "building": ["fill-color": "#47423c"],
        "highway_path": ["line-color": "#6d655c"], "highway_minor": ["line-color": "#7b736a"], "highway_major_casing": ["line-color": "#2b2825"],
        "highway_major_inner": ["line-color": "#a39a8e"], "highway_major_subtle": ["line-color": "#8c8478"], "highway_motorway_casing": ["line-color": "#2b2825"],
        "highway_motorway_inner": ["line-color": "#d9a35b"], "highway_motorway_subtle": ["line-color": "#9a7a4a"], "railway": ["line-color": "#6a6259"],
        "boundary_state": ["line-color": "#8a8176"], "boundary_country_z0-4": ["line-color": "#a39a8e"], "boundary_country_z5-": ["line-color": "#a39a8e"]
    ]
    private static let labelText = "#f6f1e7"
    private static let labelColors: [(String, String)] = [("^water", "#7fd0ff"), ("^highway_name", "#e9c98f"), ("^place_(state|country)", "#ffd479"), ("^place_(city|town)", "#ffffff")]

    /// [h 0-360, s 0-1, l 0-1, a] for "#abc", "rgb()", "rgba()", "hsl()", "hsla()", or nil.
    static func parseColor(_ input: String) -> [Double]? {
        let v = input.trimmingCharacters(in: .whitespaces).lowercased()
        func nums(_ inner: String) -> [Double?] {
            inner.split(whereSeparator: { " ,/".contains($0) }).map { x in x.hasSuffix("%") ? Double(x.dropLast()).map { $0 / 100 * 255 } : Double(x) }
        }
        var r = 0.0, g = 0.0, b = 0.0, a = 1.0
        if v.hasPrefix("#") {
            var h = String(v.dropFirst())
            if h.count == 3 || h.count == 4 { h = h.map { "\($0)\($0)" }.joined() }
            guard h.count == 6 || h.count == 8, let n = UInt64(h, radix: 16) else { return nil }
            if h.count == 6 { r = Double((n >> 16) & 255) / 255; g = Double((n >> 8) & 255) / 255; b = Double(n & 255) / 255 }
            else { r = Double((n >> 24) & 255) / 255; g = Double((n >> 16) & 255) / 255; b = Double((n >> 8) & 255) / 255; a = Double(n & 255) / 255 }
        } else if (v.hasPrefix("rgb")), let o = v.firstIndex(of: "("), let c = v.lastIndex(of: ")") {
            let n = nums(String(v[v.index(after: o)..<c]))
            guard n.count >= 3, !n.contains(where: { $0 == nil }) else { return nil }
            r = n[0]! / 255; g = n[1]! / 255; b = n[2]! / 255
            if n.count > 3 { a = n[3]! > 1 ? n[3]! / 255 : n[3]! }
        } else if v.hasPrefix("hsl"), let o = v.firstIndex(of: "("), let c = v.lastIndex(of: ")") {
            let n = v[v.index(after: o)..<c].split(whereSeparator: { " ,/".contains($0) }).map { Double($0.replacingOccurrences(of: "%", with: "")) }
            guard n.count >= 3, !n.contains(where: { $0 == nil }) else { return nil }
            return [((n[0]!.truncatingRemainder(dividingBy: 360)) + 360).truncatingRemainder(dividingBy: 360), n[1]! / 100, n[2]! / 100, n.count > 3 ? n[3]! : 1]
        } else { return nil }
        let mx = max(r, g, b), mn = min(r, g, b), l = (mx + mn) / 2, d = mx - mn
        if d == 0 { return [0, 0, l, a] }
        let sat = d / (1 - abs(2 * l - 1))
        let hue = mx == r ? (g - b) / d + (g < b ? 6 : 0) : mx == g ? (b - r) / d + 2 : (r - g) / d + 4
        return [hue * 60, sat, l, a]
    }

    /// Neutrals become a warm grey, tinted colours keep their hue; everything gets lighter.
    static func liftColor(_ input: String, boost: Double = 0) -> String {
        guard let c = parseColor(input) else { return input }
        let neutral = c[1] < 0.2
        let hue = neutral ? 32 : c[0], sat = neutral ? 0.07 : c[1] * 0.8
        let light = min(0.9, (neutral ? 0.2 : 0.22) + c[2] * 0.55 + boost)
        return String(format: "hsla(%.0f, %.0f%%, %.1f%%, %g)", hue, sat * 100, light * 100, c[3])
    }

    private static func lift(_ v: Any, _ boost: Double) -> Any {
        if let s = v as? String { return liftColor(s, boost: boost) }
        if let a = v as? [Any] { return a.enumerated().map { i, x in i == 0 && x is String ? x : lift(x, boost) } }
        if let o = v as? [String: Any] {
            return o.reduce(into: [String: Any]()) { out, kv in
                if kv.key == "stops", let st = kv.value as? [[Any]] { out[kv.key] = st.map { $0.count == 2 ? [$0[0], lift($0[1], boost)] : $0 } }
                else { out[kv.key] = lift(kv.value, boost) }
            }
        }
        return v
    }

    /// The style with every colour lifted and the fixed colours for water, roads, parks and labels applied.
    static func liftStyle(_ style: [String: Any]) -> [String: Any] {
        var out = style
        let layers = (style["layers"] as? [[String: Any]] ?? []).map { layer -> [String: Any] in
            guard var paint = layer["paint"] as? [String: Any] else { return layer }
            let id = layer["id"] as? String ?? "", type = layer["type"] as? String ?? ""
            for k in paint.keys where colorKeys.contains(k) { paint[k] = lift(paint[k]!, k == "line-color" ? 0.1 : 0) }
            darkPaint[id]?.forEach { paint[$0.key] = $0.value }
            if type == "symbol", paint["text-color"] is String {
                paint["text-color"] = labelColors.first { id.range(of: $0.0, options: .regularExpression) != nil }?.1 ?? labelText
                paint["text-halo-color"] = id.hasPrefix("water") ? "#0f3556" : "#1a1816"
                paint["text-halo-width"] = 1.6
            }
            var l = layer; l["paint"] = paint; return l
        }
        out["layers"] = layers
        return out
    }

    /// The style for the theme. A configured MAP_STYLE_URL always wins; the dark one falls back to the plain URL.
    static func source(dark: Bool) async -> MapStyleSource {
        if let u = URL(string: Config.mapStyleURL), !Config.mapStyleURL.isEmpty { return .url(u) }
        if !dark { return .url(light) }
        do {
            let (data, _) = try await URLSession.shared.data(from: Self.dark)
            guard let o = try JSONSerialization.jsonObject(with: data) as? [String: Any] else { return .url(Self.dark) }
            let file = FileManager.default.temporaryDirectory.appendingPathComponent("cg-dark-style.json")
            try JSONSerialization.data(withJSONObject: liftStyle(o)).write(to: file)
            return .file(file)
        } catch { return .url(Self.dark) }
    }
}
