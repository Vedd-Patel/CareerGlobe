import Foundation

/// A region the map is centred on and limited to. Choosing a region zooms the map to it and keeps the camera
/// inside it, so only that part of the world is shown. India is the only region today; add more here.
struct Region: Identifiable, Equatable {
    let id: String, name: String
    let west: Double, south: Double, east: Double, north: Double
    static let india = Region(id: "in", name: "India", west: 67.5, south: 6.0, east: 98.0, north: 37.5)
    static let all = [india]
    static func byId(_ id: String?) -> Region { all.first { $0.id == id } ?? india }
}
