import AVFoundation
import UIKit
import CoreMedia
import CoreVideo
import CoreText
import AudioToolbox
import Photos

public final class CameraManager: NSObject, ObservableObject {
    public static let shared = CameraManager()
    
    @Published public var isRunning: Bool = false
    @Published public var isRecording: Bool = false
    @Published public var isPaused: Bool = false
    @Published public var recordingDuration: TimeInterval = 0
    @Published public var isTorchOn: Bool = false
    @Published public var currentLens: CameraLens = .front
    @Published public var currentZoom: CGFloat = 1.0
    @Published public var lastCapturedPhoto: UIImage?
    
    public let session = AVCaptureSession()
    private let sessionQueue = DispatchQueue(label: "com.floatcam.pro.sessionQueue")
    private let videoDataQueue = DispatchQueue(label: "com.floatcam.pro.videoDataQueue", qos: .userInteractive)
    private let recordingQueue = DispatchQueue(label: "com.floatcam.pro.recordingQueue", qos: .userInitiated)
    
    private var videoDeviceInput: AVCaptureDeviceInput?
    private var audioDeviceInput: AVCaptureDeviceInput?
    private let photoOutput = AVCapturePhotoOutput()
    private let videoDataOutput = AVCaptureVideoDataOutput()
    private let audioDataOutput = AVCaptureAudioDataOutput()
    
    private var recordingTimer: Timer?
    private var tempVideoURL: URL?
    private var assetWriter: AVAssetWriter?
    private var assetWriterVideoInput: AVAssetWriterInput?
    private var assetWriterAudioInput: AVAssetWriterInput?
    private var isAssetWriterSessionStarted: Bool = false
    private var didAppendAudioSample: Bool = false
    private var activeSettings: CameraSettings?
    
    private var isWriterPaused: Bool = false
    private var pauseStartTime: CMTime = .zero
    private var totalPausedDuration: CMTime = .zero
    private var shouldKeepSessionRunning: Bool = false
    
    private override init() {
        super.init()
        setupSessionObservers()
    }
    
    private func setupSessionObservers() {
        let nc = NotificationCenter.default
        nc.addObserver(self, selector: #selector(handleSessionInterrupted(_:)), name: .AVCaptureSessionWasInterrupted, object: session)
        nc.addObserver(self, selector: #selector(handleSessionInterruptionEnded(_:)), name: .AVCaptureSessionInterruptionEnded, object: session)
        nc.addObserver(self, selector: #selector(handleSessionRuntimeError(_:)), name: .AVCaptureSessionRuntimeError, object: session)
        nc.addObserver(self, selector: #selector(handleAppDidBecomeActive), name: UIApplication.didBecomeActiveNotification, object: nil)
    }
    
    @objc private func handleSessionInterrupted(_ notification: Notification) {
        print("AVCaptureSession interrupted")
    }
    
    @objc private func handleSessionInterruptionEnded(_ notification: Notification) {
        restartSessionIfNeeded()
    }
    
    @objc private func handleSessionRuntimeError(_ notification: Notification) {
        restartSessionIfNeeded()
    }
    
    @objc private func handleAppDidBecomeActive() {
        restartSessionIfNeeded()
    }
    
    private func restartSessionIfNeeded() {
        guard shouldKeepSessionRunning else { return }
        sessionQueue.async { [weak self] in
            guard let self = self else { return }
            if !self.session.isRunning {
                PiPManager.shared.configureAudioSession(audioEnabled: self.activeSettings?.audioEnabled)
                self.session.startRunning()
                PiPManager.shared.flushDisplayLayer()
                DispatchQueue.main.async {
                    self.isRunning = self.session.isRunning
                }
            }
        }
    }
    
    public func startSession(settings: CameraSettings) {
        guard AVCaptureDevice.authorizationStatus(for: .video) == .authorized else { return }
        self.activeSettings = settings
        self.shouldKeepSessionRunning = true
        DispatchQueue.main.async {
            UIApplication.shared.isIdleTimerDisabled = settings.keepScreenOn
        }
        
        sessionQueue.async { [weak self] in
            guard let self = self else { return }
            guard !self.session.isRunning else { return }
            
            self.session.beginConfiguration()
            self.session.automaticallyConfiguresApplicationAudioSession = false
            
            // Resolution preset
            switch settings.resolution {
            case .hd720p:
                if self.session.canSetSessionPreset(.hd1280x720) {
                    self.session.sessionPreset = .hd1280x720
                }
            case .fhd1080p:
                if self.session.canSetSessionPreset(.hd1920x1080) {
                    self.session.sessionPreset = .hd1920x1080
                }
            case .uhd4k:
                if self.session.canSetSessionPreset(.hd4K3840x2160) {
                    self.session.sessionPreset = .hd4K3840x2160
                } else if self.session.canSetSessionPreset(.hd1920x1080) {
                    self.session.sessionPreset = .hd1920x1080
                }
            }
            
            // Video Input
            self.setupVideoInput(for: settings.lens)
            
            // Audio Input (Safe check: only add if audio is authorized and enabled)
            if settings.audioEnabled {
                self.setupAudioInput()
            }
            
            // Multitasking Camera Access (allows camera feed to stay live during PiP over other apps)
            if self.session.isMultitaskingCameraAccessSupported {
                self.session.isMultitaskingCameraAccessEnabled = true
            }
            
            // Photo Output
            if self.session.canAddOutput(self.photoOutput) {
                self.session.addOutput(self.photoOutput)
            }
            
            // Video Data Output (Feeds AVSampleBufferDisplayLayer for PiP & AssetWriter)
            if self.session.canAddOutput(self.videoDataOutput) {
                self.videoDataOutput.videoSettings = [
                    kCVPixelBufferPixelFormatTypeKey as String: Int(kCVPixelFormatType_32BGRA)
                ]
                self.videoDataOutput.alwaysDiscardsLateVideoFrames = true
                self.videoDataOutput.setSampleBufferDelegate(self, queue: self.videoDataQueue)
                self.session.addOutput(self.videoDataOutput)
                
                if let connection = self.videoDataOutput.connection(with: .video) {
                    if connection.isVideoOrientationSupported {
                        connection.videoOrientation = .portrait
                    }
                    if connection.isVideoMirroringSupported {
                        connection.automaticallyAdjustsVideoMirroring = false
                        connection.isVideoMirrored = (settings.lens == .front && settings.mirrorFrontCamera)
                    }
                }
            }
            
            // Audio Data Output
            if settings.audioEnabled && self.session.canAddOutput(self.audioDataOutput) {
                self.audioDataOutput.setSampleBufferDelegate(self, queue: self.videoDataQueue)
                self.session.addOutput(self.audioDataOutput)
            }
            
            self.session.commitConfiguration()
            self.session.startRunning()
            
            DispatchQueue.main.async {
                self.isRunning = self.session.isRunning
                self.currentLens = settings.lens
                PiPManager.shared.updateHUD(isRecording: false, duration: 0, lens: settings.lens, resolution: settings.resolution)
                RemoteControlManager.shared.updateNowPlaying()
            }
        }
    }
    
    public func stopSession() {
        shouldKeepSessionRunning = false
        if isRecording {
            stopRecording()
        }
        DispatchQueue.main.async {
            UIApplication.shared.isIdleTimerDisabled = false
        }
        sessionQueue.async { [weak self] in
            guard let self = self else { return }
            if self.session.isRunning {
                self.session.stopRunning()
                DispatchQueue.main.async {
                    self.isRunning = false
                }
            }
        }
    }
    
    public func flipCamera() {
        sessionQueue.async { [weak self] in
            guard let self = self else { return }
            let targetLens: CameraLens = (self.currentLens == .front) ? .back : .front
            
            self.session.beginConfiguration()
            if let currentInput = self.videoDeviceInput {
                self.session.removeInput(currentInput)
            }
            self.setupVideoInput(for: targetLens)
            
            if let connection = self.videoDataOutput.connection(with: .video) {
                if connection.isVideoOrientationSupported {
                    connection.videoOrientation = .portrait
                }
                if connection.isVideoMirroringSupported {
                    connection.automaticallyAdjustsVideoMirroring = false
                    connection.isVideoMirrored = (targetLens == .front)
                }
            }
            self.session.commitConfiguration()
            
            DispatchQueue.main.async {
                self.currentLens = targetLens
                self.isTorchOn = false
                PiPManager.shared.updateHUD(isRecording: self.isRecording, duration: self.recordingDuration, lens: targetLens)
                RemoteControlManager.shared.updateNowPlaying()
            }
        }
    }
    
    public func toggleTorch() {
        guard currentLens == .back,
              let device = videoDeviceInput?.device,
              device.hasTorch else { return }
        
        do {
            try device.lockForConfiguration()
            let newTorch = !isTorchOn
            device.torchMode = newTorch ? .on : .off
            device.unlockForConfiguration()
            DispatchQueue.main.async {
                self.isTorchOn = newTorch
            }
        } catch {
            print("Torch error: \(error)")
        }
    }
    
    public func setZoom(_ factor: CGFloat) {
        guard let device = videoDeviceInput?.device else { return }
        do {
            try device.lockForConfiguration()
            let clamped = max(1.0, min(factor, device.activeFormat.videoMaxZoomFactor))
            device.videoZoomFactor = clamped
            device.unlockForConfiguration()
            DispatchQueue.main.async {
                self.currentZoom = clamped
            }
        } catch {
            print("Zoom error: \(error)")
        }
    }
    
    public func takePhoto() {
        guard AVCaptureDevice.authorizationStatus(for: .video) == .authorized else { return }
        sessionQueue.async { [weak self] in
            guard let self = self else { return }
            let settings = AVCapturePhotoSettings()
            self.photoOutput.capturePhoto(with: settings, delegate: self)
            HapticManager.shared.recordHaptic()
        }
    }
    
    public func toggleRecording() {
        if isRecording {
            stopRecording()
        } else {
            startRecording()
        }
    }
    
    public func startRecording() {
        guard !isRecording, AVCaptureDevice.authorizationStatus(for: .video) == .authorized else { return }
        
        let tempDir = FileManager.default.temporaryDirectory
        let fileName = "FloatCam_VID_\(Int(Date().timeIntervalSince1970)).mp4"
        let outputURL = tempDir.appendingPathComponent(fileName)
        self.tempVideoURL = outputURL
        
        recordingQueue.async { [weak self] in
            guard let self = self else { return }
            do {
                if FileManager.default.fileExists(atPath: outputURL.path) {
                    try? FileManager.default.removeItem(at: outputURL)
                }
                let writer = try AVAssetWriter(outputURL: outputURL, fileType: .mp4)
                self.assetWriter = writer
                self.assetWriterVideoInput = nil
                self.assetWriterAudioInput = nil
                self.isAssetWriterSessionStarted = false
                self.didAppendAudioSample = false
                self.isWriterPaused = false
                self.pauseStartTime = .zero
                self.totalPausedDuration = .zero
            } catch {
                print("Failed to initialize AVAssetWriter: \(error)")
                return
            }
            
            DispatchQueue.main.async {
                self.isRecording = true
                self.isPaused = false
                self.recordingDuration = 0
                PiPManager.shared.updateHUD(isRecording: true, duration: 0, lens: self.currentLens)
                PiPManager.shared.invalidatePlaybackState()
                RemoteControlManager.shared.updateNowPlaying()
                HapticManager.shared.recordHaptic()
                
                self.recordingTimer = Timer.scheduledTimer(withTimeInterval: 1.0, repeats: true) { [weak self] _ in
                    guard let self = self, self.isRecording else { return }
                    self.recordingDuration += 1
                    PiPManager.shared.updateHUD(isRecording: true, duration: self.recordingDuration, lens: self.currentLens)
                }
            }
        }
    }
    
    public func stopRecording() {
        guard isRecording else { return }
        
        DispatchQueue.main.async {
            self.isRecording = false
            self.isPaused = false
            self.recordingTimer?.invalidate()
            self.recordingTimer = nil
            PiPManager.shared.updateHUD(isRecording: false, duration: 0, lens: self.currentLens)
            PiPManager.shared.invalidatePlaybackState()
            RemoteControlManager.shared.updateNowPlaying()
            HapticManager.shared.recordHaptic()
        }
        
        recordingQueue.async { [weak self] in
            guard let self = self, let writer = self.assetWriter else { return }
            
            self.assetWriterVideoInput?.markAsFinished()
            if self.didAppendAudioSample {
                self.assetWriterAudioInput?.markAsFinished()
            }
            
            writer.finishWriting { [weak self] in
                guard let self = self else { return }
                let url = self.tempVideoURL
                self.assetWriter = nil
                self.assetWriterVideoInput = nil
                self.assetWriterAudioInput = nil
                self.isAssetWriterSessionStarted = false
                self.didAppendAudioSample = false
                self.isWriterPaused = false
                self.totalPausedDuration = .zero
                
                print("AVAssetWriter finished with status: \(writer.status.rawValue), error: \(String(describing: writer.error))")
                
                if let url = url {
                    DispatchQueue.main.async {
                        MediaManager.shared.saveVideo(at: url) { success in
                            print("Save video completion success: \(success)")
                            try? FileManager.default.removeItem(at: url)
                        }
                    }
                }
            }
        }
    }
    
    private func appendVideoSampleBuffer(_ sampleBuffer: CMSampleBuffer) {
        recordingQueue.async { [weak self] in
            guard let self = self, self.isRecording, !self.isWriterPaused, let writer = self.assetWriter else { return }
            
            let pts = CMSampleBufferGetPresentationTimeStamp(sampleBuffer)
            if !self.isAssetWriterSessionStarted {
                if self.assetWriterVideoInput == nil {
                    var width = 1080
                    var height = 1920
                    if let formatDesc = CMSampleBufferGetFormatDescription(sampleBuffer) {
                        let dim = CMVideoFormatDescriptionGetDimensions(formatDesc)
                        width = (Int(dim.width) / 2) * 2
                        height = (Int(dim.height) / 2) * 2
                    }
                    
                    let videoSettings: [String: Any] = [
                        AVVideoCodecKey: AVVideoCodecType.h264,
                        AVVideoWidthKey: width,
                        AVVideoHeightKey: height,
                        AVVideoCompressionPropertiesKey: [
                            AVVideoAverageBitRateKey: 6_000_000,
                            AVVideoProfileLevelKey: AVVideoProfileLevelH264HighAutoLevel
                        ]
                    ]
                    let vInput = AVAssetWriterInput(mediaType: .video, outputSettings: videoSettings)
                    vInput.expectsMediaDataInRealTime = true
                    if writer.canAdd(vInput) {
                        writer.add(vInput)
                        self.assetWriterVideoInput = vInput
                    }
                    
                    let canRecordAudio = (self.activeSettings?.audioEnabled == true && AVCaptureDevice.authorizationStatus(for: .audio) == .authorized && self.audioDeviceInput != nil)
                    if canRecordAudio && self.assetWriterAudioInput == nil {
                        let audioSettings: [String: Any] = [
                            AVFormatIDKey: kAudioFormatMPEG4AAC,
                            AVNumberOfChannelsKey: 2,
                            AVSampleRateKey: 44100.0,
                            AVEncoderBitRateKey: 128_000
                        ]
                        let aInput = AVAssetWriterInput(mediaType: .audio, outputSettings: audioSettings)
                        aInput.expectsMediaDataInRealTime = true
                        if writer.canAdd(aInput) {
                            writer.add(aInput)
                            self.assetWriterAudioInput = aInput
                        }
                    }
                }
                
                if writer.status == .unknown {
                    writer.startWriting()
                }
                if writer.status == .writing {
                    writer.startSession(atSourceTime: pts)
                    self.isAssetWriterSessionStarted = true
                }
            }
            
            if self.isAssetWriterSessionStarted, writer.status == .writing, let input = self.assetWriterVideoInput, input.isReadyForMoreMediaData {
                input.append(sampleBuffer)
            }
        }
    }
    
    private func appendAudioSampleBuffer(_ sampleBuffer: CMSampleBuffer) {
        recordingQueue.async { [weak self] in
            guard let self = self, self.isRecording, self.isAssetWriterSessionStarted,
                  let writer = self.assetWriter, writer.status == .writing,
                  let input = self.assetWriterAudioInput, input.isReadyForMoreMediaData else { return }
            
            self.didAppendAudioSample = true
            input.append(sampleBuffer)
        }
    }
    
    private func drawRecordingBadge(on pixelBuffer: CVPixelBuffer, duration: TimeInterval, isPaused: Bool) {
        CVPixelBufferLockBaseAddress(pixelBuffer, [])
        defer { CVPixelBufferUnlockBaseAddress(pixelBuffer, []) }
        
        let width = CVPixelBufferGetWidth(pixelBuffer)
        let height = CVPixelBufferGetHeight(pixelBuffer)
        guard let baseAddress = CVPixelBufferGetBaseAddress(pixelBuffer) else { return }
        let bytesPerRow = CVPixelBufferGetBytesPerRow(pixelBuffer)
        let colorSpace = CGColorSpaceCreateDeviceRGB()
        let bitmapInfo = CGBitmapInfo.byteOrder32Little.rawValue | CGImageAlphaInfo.premultipliedFirst.rawValue
        
        guard let context = CGContext(
            data: baseAddress,
            width: width,
            height: height,
            bitsPerComponent: 8,
            bytesPerRow: bytesPerRow,
            space: colorSpace,
            bitmapInfo: bitmapInfo
        ) else { return }
        
        let totalSec = Int(duration)
        let min = totalSec / 60
        let sec = totalSec % 60
        let timeStr = String(format: "%02d:%02d", min, sec)
        
        let scale = max(1.0, CGFloat(width) / 720.0)
        let badgeWidth: CGFloat = 260 * scale
        let badgeHeight: CGFloat = 64 * scale
        let badgeX: CGFloat = (CGFloat(width) - badgeWidth) / 2.0
        let badgeY: CGFloat = CGFloat(height) - (120 * scale)
        let badgeRect = CGRect(x: badgeX, y: badgeY, width: badgeWidth, height: badgeHeight)
        
        context.saveGState()
        
        // 1. Semi-transparent dark pill background
        context.setFillColor(UIColor(red: 0.05, green: 0.06, blue: 0.08, alpha: 0.85).cgColor)
        let pillPath = UIBezierPath(roundedRect: badgeRect, cornerRadius: badgeHeight / 2.0)
        context.addPath(pillPath.cgPath)
        context.fillPath()
        
        // 2. Pill Border
        context.setStrokeColor(UIColor.white.withAlphaComponent(0.25).cgColor)
        context.setLineWidth(1.5 * scale)
        context.addPath(pillPath.cgPath)
        context.strokePath()
        
        // 3. Status Indicator Dot (Red = Recording)
        let dotRadius: CGFloat = 8 * scale
        let dotCenter = CGPoint(x: badgeX + (22 * scale) + dotRadius, y: badgeY + (badgeHeight / 2.0))
        let dotRect = CGRect(x: dotCenter.x - dotRadius, y: dotCenter.y - dotRadius, width: dotRadius * 2, height: dotRadius * 2)
        context.setFillColor(UIColor.systemRed.cgColor)
        context.fillEllipse(in: dotRect)
        
        // 4. Timer Text ("REC 00:15")
        let text = "REC \(timeStr)"
        let fontSize: CGFloat = 24 * scale
        let font = UIFont.monospacedDigitSystemFont(ofSize: fontSize, weight: .bold)
        let attrs: [NSAttributedString.Key: Any] = [
            .font: font,
            .foregroundColor: UIColor.white
        ]
        let attrString = NSAttributedString(string: text, attributes: attrs)
        let line = CTLineCreateWithAttributedString(attrString)
        let textX = badgeX + (44 * scale) + (dotRadius * 2)
        let textY = badgeY + (badgeHeight / 2.0) - (fontSize / 2.8)
        context.textPosition = CGPoint(x: textX, y: textY)
        CTLineDraw(line, context)
        
        context.restoreGState()
    }
    
    private func makeBadgedSampleBuffer(from originalSampleBuffer: CMSampleBuffer, duration: TimeInterval, isPaused: Bool) -> CMSampleBuffer? {
        return autoreleasepool { () -> CMSampleBuffer? in
            guard let originalPixelBuffer = CMSampleBufferGetImageBuffer(originalSampleBuffer),
                  let pixelBuffer = originalPixelBuffer.deepCopy() else { return nil }
            
            // Draw recording badge ONLY onto the isolated copied pixel buffer
            self.drawRecordingBadge(on: pixelBuffer, duration: duration, isPaused: isPaused)
            
            var formatDescription: CMVideoFormatDescription?
            let statusDesc = CMVideoFormatDescriptionCreateForImageBuffer(
                allocator: kCFAllocatorDefault,
                imageBuffer: pixelBuffer,
                formatDescriptionOut: &formatDescription
            )
            guard statusDesc == noErr, let formatDesc = formatDescription else { return nil }
            
            var timingInfo = CMSampleTimingInfo(
                duration: CMSampleBufferGetDuration(originalSampleBuffer),
                presentationTimeStamp: CMSampleBufferGetPresentationTimeStamp(originalSampleBuffer),
                decodeTimeStamp: CMSampleBufferGetDecodeTimeStamp(originalSampleBuffer)
            )
            
            var badgedBuffer: CMSampleBuffer?
            let statusBuffer = CMSampleBufferCreateReadyWithImageBuffer(
                allocator: kCFAllocatorDefault,
                imageBuffer: pixelBuffer,
                formatDescription: formatDesc,
                sampleTiming: &timingInfo,
                sampleBufferOut: &badgedBuffer
            )
            
            guard statusBuffer == noErr, let buffer = badgedBuffer else { return nil }
            
            // Mark for immediate display in AVSampleBufferDisplayLayer
            if let attachmentsArray = CMSampleBufferGetSampleAttachmentsArray(buffer, createIfNecessary: true) {
                if CFArrayGetCount(attachmentsArray) > 0 {
                    let element = CFArrayGetValueAtIndex(attachmentsArray, 0)
                    let dict = unsafeBitCast(element, to: CFMutableDictionary.self)
                    let key = Unmanaged.passUnretained(kCMSampleAttachmentKey_DisplayImmediately).toOpaque()
                    let value = Unmanaged.passUnretained(kCFBooleanTrue).toOpaque()
                    CFDictionarySetValue(dict, key, value)
                }
            }
            
            return buffer
        }
    }
    
    private func setupVideoInput(for lens: CameraLens) {
        let position: AVCaptureDevice.Position = (lens == .front) ? .front : .back
        guard let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: position),
              let input = try? AVCaptureDeviceInput(device: device) else { return }
        
        if session.canAddInput(input) {
            session.addInput(input)
            self.videoDeviceInput = input
        }
    }
    
    private func setupAudioInput() {
        guard AVCaptureDevice.authorizationStatus(for: .audio) == .authorized else { return }
        guard let device = AVCaptureDevice.default(for: .audio),
              let input = try? AVCaptureDeviceInput(device: device) else { return }
        
        if session.canAddInput(input) {
            session.addInput(input)
            self.audioDeviceInput = input
        }
    }
}

// MARK: - Photo Capture Delegate
extension CameraManager: AVCapturePhotoCaptureDelegate {
    public func photoOutput(_ output: AVCapturePhotoOutput, didFinishProcessingPhoto photo: AVCapturePhoto, error: Error?) {
        guard error == nil,
              let data = photo.fileDataRepresentation(),
              let image = UIImage(data: data) else { return }
        
        DispatchQueue.main.async {
            self.lastCapturedPhoto = image
            MediaManager.shared.savePhoto(image) { _ in }
        }
    }
}

// MARK: - Video and Audio Data Output Sample Buffer Delegates
extension CameraManager: AVCaptureVideoDataOutputSampleBufferDelegate, AVCaptureAudioDataOutputSampleBufferDelegate {
    public func captureOutput(_ output: AVCaptureOutput, didOutput sampleBuffer: CMSampleBuffer, from connection: AVCaptureConnection) {
        if output == self.videoDataOutput {
            if self.isRecording {
                // 1. Pristine original camera buffer is written directly to the recording file.
                // ZERO text, ZERO badges, ZERO timestamps in the saved video.
                self.appendVideoSampleBuffer(sampleBuffer)
                
                // 2. Floating PiP preview displays the live badge on an isolated buffer copy
                if (self.activeSettings?.showLiveRecordBadge ?? false),
                   let badgedBuffer = self.makeBadgedSampleBuffer(from: sampleBuffer, duration: self.recordingDuration, isPaused: self.isPaused) {
                    PiPManager.shared.enqueue(sampleBuffer: badgedBuffer)
                } else {
                    PiPManager.shared.enqueue(sampleBuffer: sampleBuffer)
                }
            } else {
                PiPManager.shared.enqueue(sampleBuffer: sampleBuffer)
            }
        } else if output == self.audioDataOutput {
            if self.isRecording {
                self.appendAudioSampleBuffer(sampleBuffer)
            }
        }
    }
}

// MARK: - CVPixelBuffer Deep Copy Helper
extension CVPixelBuffer {
    func deepCopy() -> CVPixelBuffer? {
        let width = CVPixelBufferGetWidth(self)
        let height = CVPixelBufferGetHeight(self)
        let formatType = CVPixelBufferGetPixelFormatType(self)
        let attachments = CVBufferGetAttachments(self, .shouldPropagate)
        
        var destinationBuffer: CVPixelBuffer?
        let status = CVPixelBufferCreate(
            kCFAllocatorDefault,
            width,
            height,
            formatType,
            attachments,
            &destinationBuffer
        )
        guard status == kCVReturnSuccess, let copy = destinationBuffer else { return nil }
        
        CVPixelBufferLockBaseAddress(self, .readOnly)
        CVPixelBufferLockBaseAddress(copy, CVPixelBufferLockFlags(rawValue: 0))
        defer {
            CVPixelBufferUnlockBaseAddress(copy, CVPixelBufferLockFlags(rawValue: 0))
            CVPixelBufferUnlockBaseAddress(self, .readOnly)
        }
        
        guard let srcBase = CVPixelBufferGetBaseAddress(self),
              let destBase = CVPixelBufferGetBaseAddress(copy) else { return copy }
        
        let bytesPerRowSrc = CVPixelBufferGetBytesPerRow(self)
        let bytesPerRowDest = CVPixelBufferGetBytesPerRow(copy)
        
        if bytesPerRowSrc == bytesPerRowDest {
            memcpy(destBase, srcBase, height * bytesPerRowSrc)
        } else {
            let rowBytesToCopy = min(bytesPerRowSrc, bytesPerRowDest)
            var srcRow = srcBase
            var destRow = destBase
            for _ in 0..<height {
                memcpy(destRow, srcRow, rowBytesToCopy)
                srcRow = srcRow.advanced(by: bytesPerRowSrc)
                destRow = destRow.advanced(by: bytesPerRowDest)
            }
        }
        
        return copy
    }
}
