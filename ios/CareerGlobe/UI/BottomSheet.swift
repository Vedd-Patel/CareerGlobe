import SwiftUI

/// Heights the sheet rests at: 0 peek (112 pt), 1 half (46%), 2 full (88%).
func sheetVisible(_ snap: Int, _ container: CGFloat) -> CGFloat { snap == 0 ? 112 : snap == 1 ? container * 0.46 : container * 0.88 }

/// Bottom sheet. It follows the finger 1:1, resists past its ends, and on release lands on the snap point nearest
/// where the flick was heading (velocity projected like iOS's deceleration). A tap on the handle steps it up.
/// Its content scrolls only when the sheet is fully open.
struct BottomSheet<Handle: View, Content: View>: View {
    @Binding var snap: Int
    @ViewBuilder var handle: () -> Handle
    @ViewBuilder var content: () -> Content
    @State private var dragStartY: CGFloat?
    @State private var y: CGFloat = 0
    @State private var dragging = false

    var body: some View {
        GeometryReader { g in
            let container = g.size.height, panel = container * 0.88
            let yFor: (Int) -> CGFloat = { panel - sheetVisible($0, container) }
            VStack(spacing: 0) {
                VStack(spacing: 0) {
                    Capsule().fill(Cg.line).frame(width: 40, height: 5).padding(.top, 8).padding(.bottom, 6)
                    handle()
                }
                .frame(maxWidth: .infinity).contentShape(Rectangle())
                .onTapGesture { withAnimation(spring) { snap = snap == 2 ? 1 : snap == 1 ? 2 : 1 } }
                .gesture(DragGesture(minimumDistance: 4, coordinateSpace: .global)
                    .onChanged { v in
                        if dragStartY == nil { dragStartY = y }
                        dragging = true
                        var ny = (dragStartY ?? y) + v.translation.height
                        let top = yFor(2), bottom = yFor(0)
                        if ny < top { ny = top + rubber(ny - top, panel) } else if ny > bottom { ny = bottom + rubber(ny - bottom, panel) }
                        y = ny
                    }
                    .onEnded { v in
                        let target = y + v.predictedEndTranslation.height - v.translation.height
                        let best = (0...2).min { abs(yFor($0) - target) < abs(yFor($1) - target) } ?? 0
                        dragStartY = nil; dragging = false
                        withAnimation(spring) { snap = best; y = yFor(best) }
                    })
                ScrollView { VStack(alignment: .leading, spacing: Space.s3) { content() }.padding(.horizontal, Space.s4).padding(.bottom, 80).frame(maxWidth: .infinity, alignment: .leading) }
                    .scrollDisabled(snap != 2)
            }
            .frame(width: g.size.width, height: panel, alignment: .top)
            .background(UnevenRoundedRectangle(topLeadingRadius: Radius.sheet, topTrailingRadius: Radius.sheet).fill(Cg.surface).shadow(color: .black.opacity(0.14), radius: 14, y: -4))
            .overlay(UnevenRoundedRectangle(topLeadingRadius: Radius.sheet, topTrailingRadius: Radius.sheet).stroke(Cg.line, lineWidth: 1))
            .offset(y: container - panel + y)
            .onAppear { y = yFor(snap) }
            .onChange(of: snap) { _, s in if !dragging { withAnimation(spring) { y = yFor(s) } } }
            .onChange(of: container) { _, _ in y = yFor(snap) }
        }
    }
    private var spring: Animation { .spring(response: 0.42, dampingFraction: 0.82) }
    private func rubber(_ over: CGFloat, _ dim: CGFloat, _ c: CGFloat = 0.55) -> CGFloat { (over * dim * c) / (dim + c * abs(over)) }
}
