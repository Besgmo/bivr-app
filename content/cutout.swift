// Removes the background from the generated card pictures, on this Mac.
//
//   swift cutout.swift            run from the content folder: reads images/, writes cutout/
//
// A sticker drawn on flat magenta is keyed out by colour. Anything else goes
// through the Mac's own subject detection. Each picture comes out as a
// transparent PNG, trimmed to the subject and at most 1024 px on its longer side.

import CoreImage
import Foundation
import ImageIO
import UniformTypeIdentifiers
import Vision

let context = CIContext()
let space = CGColorSpace(name: CGColorSpace.sRGB)!

/// Closer to the background colour than this is background; farther than
/// `far` is the sticker; between them is the soft edge of its white border.
let near = 70.0
let far = 200.0

/// The picture without its magenta background, or nil when it has none.
func keyed(_ image: CGImage) -> CGImage? {
    let width = image.width
    let height = image.height
    guard
        width > 16, height > 16,
        let canvas = CGContext(
            data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: width * 4,
            space: space, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        ),
        let data = canvas.data
    else { return nil }
    canvas.draw(image, in: CGRect(x: 0, y: 0, width: width, height: height))
    let pixels = data.bindMemory(to: UInt8.self, capacity: width * height * 4)

    let corners = [(4, 4), (width - 5, 4), (4, height - 5), (width - 5, height - 5)]
        .map { x, y -> (Double, Double, Double) in
            let i = (y * width + x) * 4
            return (Double(pixels[i]), Double(pixels[i + 1]), Double(pixels[i + 2]))
        }
        .filter { r, g, b in r > 170 && b > 170 && g < 110 }
    if corners.count < 3 { return nil }
    let count = Double(corners.count)
    let back = (
        corners.reduce(0) { $0 + $1.0 } / count,
        corners.reduce(0) { $0 + $1.1 } / count,
        corners.reduce(0) { $0 + $1.2 } / count
    )
    func distance(_ index: Int) -> Double {
        let i = index * 4
        let r = Double(pixels[i]) - back.0
        let g = Double(pixels[i + 1]) - back.1
        let b = Double(pixels[i + 2]) - back.2
        return (r * r + g * g + b * b).squareRoot()
    }

    // Flood from the edges, stopping at the white border.
    var seen = [Bool](repeating: false, count: width * height)
    var stack: [Int] = []
    func visit(_ index: Int) {
        if !seen[index] && distance(index) < far {
            seen[index] = true
            stack.append(index)
        }
    }
    for x in 0..<width {
        visit(x)
        visit((height - 1) * width + x)
    }
    for y in 0..<height {
        visit(y * width)
        visit(y * width + width - 1)
    }
    while let index = stack.popLast() {
        let x = index % width
        let y = index / width
        if x > 0 { visit(index - 1) }
        if x < width - 1 { visit(index + 1) }
        if y > 0 { visit(index - width) }
        if y < height - 1 { visit(index + width) }
    }

    var left = width, right = -1, top = height, bottom = -1
    for index in 0..<(width * height) {
        let d = distance(index)
        var alpha = 1.0
        if seen[index] {
            alpha = min(max((d - near) / (far - near), 0), 1)
        } else if d < near {
            alpha = 0  // magenta closed inside the sticker, between an arm and the body
        }
        if alpha < 1 {
            // Premultiplied white: the edge fades out of the border, with no pink fringe.
            let value = UInt8((alpha * 255).rounded())
            for channel in 0..<4 { pixels[index * 4 + channel] = value }
        }
        if alpha > 0.06 {
            let x = index % width
            let y = index / width
            left = min(left, x)
            right = max(right, x)
            top = min(top, y)
            bottom = max(bottom, y)
        }
    }
    // The two pixels inside the cut still carry a pink tint; they are border, so paint them.
    var rim = seen
    for _ in 0..<2 {
        let previous = rim
        for index in 0..<(width * height) where !previous[index] {
            let x = index % width
            let y = index / width
            let touches = (x > 0 && previous[index - 1]) || (x < width - 1 && previous[index + 1]) ||
                (y > 0 && previous[index - width]) || (y < height - 1 && previous[index + width])
            if touches {
                rim[index] = true
                if pixels[index * 4 + 3] == 255 {
                    for channel in 0..<3 { pixels[index * 4 + channel] = 255 }
                }
            }
        }
    }
    if right < left { return nil }
    return canvas.makeImage()?.cropping(
        to: CGRect(x: left, y: top, width: right - left + 1, height: bottom - top + 1)
    )
}

/// The subject as the Mac's own detection finds it.
func detected(_ image: CIImage) throws -> CGImage? {
    let request = VNGenerateForegroundInstanceMaskRequest()
    let handler = VNImageRequestHandler(ciImage: image)
    try handler.perform([request])
    guard let found = request.results?.first, !found.allInstances.isEmpty else { return nil }
    let pixels = try found.generateMaskedImage(
        ofInstances: found.allInstances,
        from: handler,
        croppedToInstancesExtent: true
    )
    let subject = CIImage(cvPixelBuffer: pixels)
    return context.createCGImage(subject, from: subject.extent, format: .RGBA8, colorSpace: space)
}

/// Scaled down so that the longer side is at most `side`.
func fitted(_ image: CGImage, _ side: Int) -> CGImage? {
    let longest = max(image.width, image.height)
    if longest <= side { return image }
    let width = image.width * side / longest
    let height = image.height * side / longest
    guard let canvas = CGContext(
        data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: 0,
        space: space, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
    ) else { return nil }
    canvas.interpolationQuality = .high
    canvas.draw(image, in: CGRect(x: 0, y: 0, width: width, height: height))
    return canvas.makeImage()
}

func cutout(_ input: URL, to output: URL, side: Int) throws -> String {
    guard
        let image = CIImage(contentsOf: input, options: [.applyOrientationProperty: true]),
        let whole = context.createCGImage(image, from: image.extent, format: .RGBA8, colorSpace: space)
    else {
        return "not a picture"
    }
    let byColour = keyed(whole)
    guard let subject = try byColour ?? detected(image) else {
        return "no subject found, redo this picture"
    }
    guard
        let small = fitted(subject, side),
        let file = CGImageDestinationCreateWithURL(output as CFURL, UTType.png.identifier as CFString, 1, nil)
    else {
        return "could not render"
    }
    CGImageDestinationAddImage(file, small, nil)
    let how = byColour == nil ? "no magenta, subject detection" : "magenta removed"
    return CGImageDestinationFinalize(file) ? "ok \(small.width)x\(small.height), \(how)" : "could not save"
}

let source = URL(fileURLWithPath: "images")
let target = URL(fileURLWithPath: "cutout")
let pictures = ((try? FileManager.default.contentsOfDirectory(at: source, includingPropertiesForKeys: nil)) ?? [])
    .filter { ["png", "jpg", "jpeg", "webp", "heic"].contains($0.pathExtension.lowercased()) }
    .sorted { $0.lastPathComponent < $1.lastPathComponent }

if pictures.isEmpty {
    print("No pictures in images/. Run this from the content folder.")
    exit(1)
}
try FileManager.default.createDirectory(at: target, withIntermediateDirectories: true)

var failed = 0
for picture in pictures {
    let name = picture.deletingPathExtension().lastPathComponent + ".png"
    let result = (try? cutout(picture, to: target.appendingPathComponent(name), side: 1024)) ?? "failed"
    if !result.hasPrefix("ok") { failed += 1 }
    print("\(picture.lastPathComponent): \(result)")
}
print("\(pictures.count - failed) of \(pictures.count) done, see cutout/")
exit(failed == 0 ? 0 : 1)
