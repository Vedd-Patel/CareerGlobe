import CoreGraphics

/// A pin projected to the screen.
struct ClusterPoint { var key: String, x: CGFloat, y: CGFloat, open: Int, matches: Int }
struct ClusterGroup: Equatable { var seed: String, members: [String] }

/// Screen-space clustering for the map: pins closer than `radius` points share one bubble. It runs on every
/// camera frame, so bubbles merge into their totals as you zoom out and split as you zoom in.
/// Points are visited best first (most matches, then most open jobs, then key) so the same pin keeps leading
/// its bubble from frame to frame.
func clusterPoints(_ points: [ClusterPoint], radius: CGFloat) -> [ClusterGroup] {
    let order = points.sorted { a, b in
        if a.matches != b.matches { return a.matches > b.matches }
        if a.open != b.open { return a.open > b.open }
        return a.key < b.key
    }
    var taken = Set<String>(), groups: [ClusterGroup] = []
    let r2 = radius * radius
    for seed in order {
        if taken.contains(seed.key) { continue }
        taken.insert(seed.key)
        var members = [seed.key]
        for p in order where !taken.contains(p.key) {
            let dx = p.x - seed.x, dy = p.y - seed.y
            if dx * dx + dy * dy <= r2 { taken.insert(p.key); members.append(p.key) }
        }
        groups.append(ClusterGroup(seed: seed.key, members: members))
    }
    return groups
}

/// 950 -> "950", 1240 -> "1.2k", 12400 -> "12k".
func compact(_ n: Int) -> String {
    if n < 1000 { return String(n) }
    if n < 10000 { return String(format: "%.1fk", Double(n) / 1000).replacingOccurrences(of: ".0k", with: "k") }
    return "\(Int((Double(n) / 1000).rounded()))k"
}

/// Bubble size from its company count.
func clusterSize(_ companies: Int) -> CGFloat { companies >= 100 ? 62 : companies >= 10 ? 46 : 34 }
