import AppKit

// Draws the Android TV launcher icons and the home-screen banner from the Nida logo
// (../branding/nida-logo.svg): the gold calligraphy on Nida's dark green (#062B22).
// The vector is drawn large first, so every size stays sharp. A logo on white also works: white is removed.
//   swift scripts/make-icons.swift            (run from androidtv/)

let root = URL(fileURLWithPath: FileManager.default.currentDirectoryPath)
let sourceRep: NSBitmapImageRep = {
    let svg = NSImage(contentsOf: root.appendingPathComponent("../branding/nida-logo.svg"))!
    let h = 2400, w = Int(Double(h) * svg.size.width / svg.size.height)
    let rep = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: w, pixelsHigh: h, bitsPerSample: 8,
                               samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB,
                               bytesPerRow: 0, bitsPerPixel: 0)!
    NSGraphicsContext.saveGraphicsState()
    NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: rep)
    svg.draw(in: NSRect(x: 0, y: 0, width: w, height: h))
    NSGraphicsContext.restoreGraphicsState()
    return rep
}()

/// Background of icons, banner and the alert card (res/values/alert_colors.xml).
let background: UInt32 = 0x062B22

/// The logo alone on transparent, cropped to its edges. White and near-white become transparent; the edge
/// pixels, a mix of gold and white, get the gold back with a partial alpha.
let cutout: NSImage = {
    let w = sourceRep.pixelsWide, h = sourceRep.pixelsHigh
    var pixels = [(CGFloat, CGFloat, CGFloat, CGFloat)](repeating: (0, 0, 0, 0), count: w * h)
    var minX = w, minY = h, maxX = 0, maxY = 0
    for y in 0..<h {
        for x in 0..<w {
            guard let c = sourceRep.colorAt(x: x, y: y)?.usingColorSpace(.deviceRGB) else { continue }
            // Distance from white, measured on the darkest channel (gold has little blue).
            let low = min(c.redComponent, c.greenComponent, c.blueComponent)
            var a = min(1, max(0, (1 - low) / 0.62)) * c.alphaComponent
            if a < 0.04 { a = 0 }
            if a > 0 {
                // Undo the mix with white: colour = (pixel - (1 - a) * white) / a.
                func unmix(_ v: CGFloat) -> CGFloat { min(1, max(0, (v - (1 - a)) / a)) }
                pixels[y * w + x] = (unmix(c.redComponent), unmix(c.greenComponent), unmix(c.blueComponent), a)
                minX = min(minX, x); maxX = max(maxX, x); minY = min(minY, y); maxY = max(maxY, y)
            }
        }
    }
    let cw = maxX - minX + 1, ch = maxY - minY + 1
    let out = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: cw, pixelsHigh: ch, bitsPerSample: 8,
                               samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB,
                               bytesPerRow: 0, bitsPerPixel: 0)!
    for y in 0..<ch {
        for x in 0..<cw {
            let p = pixels[(minY + y) * w + minX + x]
            out.setColor(NSColor(deviceRed: p.0, green: p.1, blue: p.2, alpha: p.3), atX: x, y: y)
        }
    }
    let image = NSImage(size: NSSize(width: cw, height: ch))
    image.addRepresentation(out)
    return image
}()

func color(_ hex: UInt32) -> CGColor {
    CGColor(srgbRed: CGFloat((hex >> 16) & 0xff) / 255, green: CGFloat((hex >> 8) & 0xff) / 255,
            blue: CGFloat(hex & 0xff) / 255, alpha: 1)
}

/// Solid background, logo centred at `scale` of the height (never wider than 80% of the width).
func render(width: Int, height: Int, scale: CGFloat, to url: URL) {
    let rep = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: width, pixelsHigh: height, bitsPerSample: 8,
                               samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB,
                               bytesPerRow: 0, bitsPerPixel: 0)!
    NSGraphicsContext.saveGraphicsState()
    NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: rep)
    NSGraphicsContext.current?.imageInterpolation = .high
    let ctx = NSGraphicsContext.current!.cgContext
    let w = CGFloat(width), h = CGFloat(height)
    ctx.setFillColor(color(background))
    ctx.fill(CGRect(x: 0, y: 0, width: w, height: h))
    var ah = h * scale, aw = ah * cutout.size.width / cutout.size.height
    if aw > w * 0.8 { aw = w * 0.8; ah = aw * cutout.size.height / cutout.size.width }
    cutout.draw(in: NSRect(x: (w - aw) / 2, y: (h - ah) / 2, width: aw, height: ah), from: .zero, operation: .sourceOver, fraction: 1)
    NSGraphicsContext.restoreGraphicsState()
    try! FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
    try! rep.representation(using: .png, properties: [:])!.write(to: url)
}

let res = root.appendingPathComponent("app/src/main/res")
for (density, px) in [("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)] {
    render(width: px, height: px, scale: 0.72, to: res.appendingPathComponent("mipmap-\(density)/ic_launcher.png"))
}
// Banner: 320 x 180 dp, drawn for xhdpi.
render(width: 640, height: 360, scale: 0.7, to: res.appendingPathComponent("drawable-xhdpi/tv_banner.png"))
// The logo alone, for the alert card (drawn on the card's own background).
let logoHeight = 540, logoWidth = Int(Double(logoHeight) * cutout.size.width / cutout.size.height)
let logoRep = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: logoWidth, pixelsHigh: logoHeight, bitsPerSample: 8,
                               samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB,
                               bytesPerRow: 0, bitsPerPixel: 0)!
NSGraphicsContext.saveGraphicsState()
NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: logoRep)
NSGraphicsContext.current?.imageInterpolation = .high
cutout.draw(in: NSRect(x: 0, y: 0, width: logoWidth, height: logoHeight), from: .zero, operation: .copy, fraction: 1)
NSGraphicsContext.restoreGraphicsState()
try! FileManager.default.createDirectory(at: res.appendingPathComponent("drawable-xxhdpi"), withIntermediateDirectories: true)
try! logoRep.representation(using: .png, properties: [:])!.write(to: res.appendingPathComponent("drawable-xxhdpi/nida_logo.png"))
print("Icons, banner and logo written to \(res.path)")
