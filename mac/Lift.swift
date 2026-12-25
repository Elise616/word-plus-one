import Foundation
import Vision
import CoreImage
import ImageIO
import UniformTypeIdentifiers

// Read the frame on stdin. Send only the full-resolution alpha mask back on stdout.
func lift() throws {
    let input=FileHandle.standardInput.readDataToEndOfFile()
    guard let src=CGImageSourceCreateWithData(input as CFData,nil),
          let image=CGImageSourceCreateImageAtIndex(src,0,nil),
          image.width<=1024,image.height<=1024 else {exit(2)}
    let req=VNGenerateForegroundInstanceMaskRequest()
    let handler=VNImageRequestHandler(cgImage:image,options:[:])
    try handler.perform([req])
    guard let observation=req.results?.first,!observation.allInstances.isEmpty else {exit(3)}
    let px=try observation.generateMaskedImage(ofInstances:observation.allInstances, from:handler, croppedToInstancesExtent:false)
    let ci=CIImage(cvPixelBuffer:px)
    let ctx=CIContext()
    let w=image.width,h=image.height
    var rgba=[UInt8](repeating:0,count:w*h*4)
    ctx.render(ci,toBitmap:&rgba,rowBytes:w*4,bounds:ci.extent,format:.RGBA8,colorSpace:CGColorSpaceCreateDeviceRGB())
    var alpha=Data(count:w*h)
    // Preserve the row order produced by Vision.
    for y in 0..<h {for x in 0..<w {alpha[y*w+x]=rgba[(y*w+x)*4+3]}}
    try FileHandle.standardOutput.write(contentsOf:alpha)
}
do {try lift()} catch {exit(4)}
