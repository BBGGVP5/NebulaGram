import UIKit
import AVFoundation

/// Local-only studio. Users can replace embedded lyrics with their own timed text.
final class NebulaLyricStudio: UIViewController, UITableViewDataSource, UITableViewDelegate {
    private let source: URL
    private let russian: Bool
    private let allowed: () -> Bool
    private let titleLabel = UILabel()
    private let hint = UILabel()
    private let table = UITableView()
    private let controls = UIStackView()
    private let listen = UIButton(type: .system)
    private let make = UIButton(type: .system)
    private let spark = UIButton(type: .system)
    private var score = 0
    private var lines: [(Double, String)] = []
    private var selection: ClosedRange<Int>?
    private var player: AVAudioPlayer?
    private var tick: Timer?
    private var highlighted: Int?
    private let preview = AVPlayerLayer()
    private var loop: AVPlayerLooper?
    private var movie: AVQueuePlayer?
    private var job: NebulaLyricMovie?
    private var output: URL?
    private func tr(_ ru: String, _ en: String) -> String { russian ? ru : en }

    init(path: String, russian: Bool, allowed: @escaping () -> Bool) {
        self.source = URL(fileURLWithPath: path)
        self.russian = russian
        self.allowed = allowed
        super.init(nibName: nil, bundle: nil)
        modalPresentationStyle = .fullScreen
    }
    required init?(coder: NSCoder) { fatalError() }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        preview.frame = table.convert(table.bounds, to: view)
    }
    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor(red: 0.09, green: 0.08, blue: 0.17, alpha: 1)
        let glow = CAGradientLayer()
        glow.frame = view.bounds
        glow.colors = [UIColor(red: 0.34, green: 0.26, blue: 0.55, alpha: 1).cgColor, UIColor.clear.cgColor]
        view.layer.insertSublayer(glow, at: 0)
        let bar = UIStackView()
        bar.alignment = .center
        bar.spacing = 14
        let close = UIButton(type: .system)
        close.setTitle("⌄", for: .normal)
        close.titleLabel?.font = .boldSystemFont(ofSize: 28)
        close.addTarget(self, action: #selector(done), for: .touchUpInside)
        titleLabel.text = tr("Студия", "Studio")
        titleLabel.textColor = .white
        titleLabel.font = .boldSystemFont(ofSize: 23)
        let paste = UIButton(type: .system)
        paste.setTitle(tr("Вставить LRC", "Paste LRC"), for: .normal)
        paste.addTarget(self, action: #selector(pasteLines), for: .touchUpInside)
        bar.addArrangedSubview(close)
        bar.addArrangedSubview(titleLabel)
        bar.addArrangedSubview(paste)
        hint.textColor = UIColor.white.withAlphaComponent(0.78)
        hint.font = .systemFont(ofSize: 15)
        hint.numberOfLines = 0
        table.dataSource = self
        table.delegate = self
        table.backgroundColor = .clear
        table.separatorStyle = .none
        table.rowHeight = UITableView.automaticDimension
        controls.spacing = 10
        controls.distribution = .fillEqually
        for button in [listen, make] {
            button.layer.cornerRadius = 25
            button.backgroundColor = UIColor.white.withAlphaComponent(0.15)
            button.titleLabel?.font = .boldSystemFont(ofSize: 16)
            controls.addArrangedSubview(button)
        }
        listen.setTitle(tr("Слушать", "Listen"), for: .normal)
        listen.addTarget(self, action: #selector(play), for: .touchUpInside)
        make.setTitle(tr("Создать клип", "Create clip"), for: .normal)
        make.addTarget(self, action: #selector(export), for: .touchUpInside)
        make.backgroundColor = UIColor(red: 0.27, green: 0.52, blue: 0.99, alpha: 1)
        let stack = UIStackView(arrangedSubviews: [bar, hint, table, controls])
        stack.axis = .vertical
        stack.spacing = 14
        stack.translatesAutoresizingMaskIntoConstraints = false
        stack.tintColor = .white
        view.addSubview(stack)
        let guide = view.safeAreaLayoutGuide
        NSLayoutConstraint.activate([
            stack.topAnchor.constraint(equalTo: guide.topAnchor, constant: 12),
            stack.bottomAnchor.constraint(equalTo: guide.bottomAnchor, constant: -12),
            stack.leadingAnchor.constraint(equalTo: guide.leadingAnchor, constant: 20),
            stack.trailingAnchor.constraint(equalTo: guide.trailingAnchor, constant: -20),
            controls.heightAnchor.constraint(equalToConstant: 50),
            close.widthAnchor.constraint(equalToConstant: 44)
        ])
        spark.frame.size = CGSize(width: 72, height: 72)
        spark.setTitle("✦", for: .normal)
        spark.tintColor = .yellow
        spark.titleLabel?.font = .systemFont(ofSize: 48)
        spark.isHidden = true
        spark.addTarget(self, action: #selector(catchSpark), for: .touchUpInside)
        view.addSubview(spark)
        view.layer.addSublayer(preview)
        preview.videoGravity = .resizeAspect
        preview.isHidden = true
        player = try? AVAudioPlayer(contentsOf: source)
        let asset = AVURLAsset(url: source)
        let embedded = asset.metadata.first(where: { item in
            let key = item.identifier?.rawValue.lowercased() ?? ""
            return key.contains("lyric") || key.contains("uslt") || key.contains("lyr")
        })?.stringValue
        loadLines(embedded ?? "")
    }

    private func loadLines(_ value: String) {
        stop()
        selection = nil
        lines = []
        guard let regex = try? NSRegularExpression(pattern: #"\[(\d{1,3}):(\d{2}(?:\.\d{1,3})?)\]"#) else { return }
        for raw in value.prefix(150000).split(whereSeparator: { $0.isNewline }).prefix(2000) {
            let line = String(raw) as NSString
            let matches = regex.matches(in: line as String, range: NSRange(location: 0, length: line.length))
            guard let stamp = matches.last else { continue }
            let words = line.substring(from: NSMaxRange(stamp.range)).trimmingCharacters(in: .whitespaces)
            for match in matches {
                if let min = Double(line.substring(with: match.range(at: 1))), let sec = Double(line.substring(with: match.range(at: 2))), sec < 60 {
                    lines.append((min * 60 + sec, String(words.prefix(360))))
                }
            }
        }
        lines.sort { $0.0 < $1.0 }
        hint.text = lines.isEmpty ? tr("Вставьте текст с таймкодами вида [00:01.00] из буфера обмена.", "Paste lyrics with [00:01.00] timestamps.") : tr("Выберите первую и последнюю строки. До 30 секунд.", "Choose the first and last lines. Up to 30 seconds.")
        listen.isEnabled = false
        make.isEnabled = false
        table.reloadData()
    }

    @objc private func pasteLines() {
        guard job == nil && output == nil else { return }
        loadLines(UIPasteboard.general.string ?? "")
    }
    @objc private func catchSpark() {
        score += 1
        titleLabel.text = "✦ \(score)"
        spark.center = CGPoint(x: view.bounds.width * CGFloat.random(in: 0.16...0.84), y: view.bounds.height * CGFloat.random(in: 0.32...0.74))
    }
    @objc private func done() {
        stop()
        job?.cancel()
        movie?.pause()
        loop?.disableLooping()
        preview.player = nil
        if let file = output { try? FileManager.default.removeItem(at: file) }
        dismiss(animated: true)
    }
    func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int { lines.count }
    func tableView(_ tableView: UITableView, cellForRowAt path: IndexPath) -> UITableViewCell {
        let cell = tableView.dequeueReusableCell(withIdentifier: "line") ?? UITableViewCell(style: .default, reuseIdentifier: "line")
        let current = selection?.contains(path.row) == true
        cell.textLabel?.numberOfLines = 0
        cell.textLabel?.font = .boldSystemFont(ofSize: 24)
        cell.textLabel?.text = lines[path.row].1
        cell.textLabel?.textColor = UIColor.white.withAlphaComponent(highlighted == path.row ? 1 : current ? 0.82 : 0.47)
        cell.textLabel?.layer.shadowColor = UIColor.white.cgColor
        cell.textLabel?.layer.shadowOpacity = highlighted == path.row ? 0.7 : 0
        cell.textLabel?.layer.shadowRadius = 8
        cell.textLabel?.layer.shadowOffset = .zero
        cell.backgroundColor = UIColor.white.withAlphaComponent(current ? 0.12 : 0)
        cell.selectionStyle = .none
        return cell
    }
    private func range(_ selected: ClosedRange<Int>) -> (Double, Double) {
        let i = selected.upperBound
        let finish = i + 1 < lines.count ? lines[i + 1].0 : lines[i].0 + 5
        return (lines[selected.lowerBound].0, min(finish, player?.duration ?? finish))
    }
    func tableView(_ tableView: UITableView, didSelectRowAt path: IndexPath) {
        guard job == nil && output == nil else { return }
        stop()
        let i = path.row
        let a = selection?.count == 1 ? selection?.lowerBound ?? i : i
        let proposed = min(i,a)...max(i,a)
        let (start, end) = range(proposed)
        guard end - start >= 0.3 && end - start <= 30 else {
            hint.text = tr("Выберите от 0,3 до 30 секунд", "Select 0.3 to 30 seconds")
            return
        }
        selection = proposed
        listen.isEnabled = player != nil
        make.isEnabled = true
        hint.text = String(format: "%.1f – %.1f   ·   %.1f s", start, end, end-start)
        table.reloadData()
    }
    private func stop() {
        player?.pause()
        tick?.invalidate()
        tick = nil
        if highlighted != nil { highlighted = nil; table.reloadData() }
        listen.setTitle(tr("Слушать", "Listen"), for: .normal)
    }
    @objc private func play() {
        if let movie {
            if movie.rate == 0 { movie.play(); listen.setTitle(tr("Пауза", "Pause"), for: .normal) }
            else { movie.pause(); listen.setTitle(tr("Смотреть", "Watch"), for: .normal) }
            return
        }
        guard let selection, let player else { return }
        if tick != nil { stop(); return }
        let (start, end) = range(selection)
        player.currentTime = start
        guard player.play() else { return }
        listen.setTitle(tr("Пауза", "Pause"), for: .normal)
        tick = Timer.scheduledTimer(withTimeInterval: 0.05, repeats: true) { [weak self] _ in
            guard let self, player.isPlaying, player.currentTime < end else { self?.stop(); return }
            if let i = self.lines.lastIndex(where: { $0.0 <= player.currentTime }), self.highlighted != i {
                self.highlighted = i
                self.table.reloadData()
                self.table.scrollToRow(at: IndexPath(row: i, section: 0), at: .middle, animated: !UIAccessibility.isReduceMotionEnabled)
            }
        }
    }
    @objc private func export() {
        guard let selection, allowed(), job == nil else { return }
        stop()
        if let file = output {
            movie?.pause()
            listen.setTitle(tr("Смотреть", "Watch"), for: .normal)
            let sheet = UIActivityViewController(activityItems: [file], applicationActivities: nil)
            sheet.popoverPresentationController?.sourceView = make
            sheet.popoverPresentationController?.sourceRect = make.bounds
            present(sheet, animated: true)
            return
        }
        let job = NebulaLyricMovie()
        self.job = job
        make.isEnabled = false
        listen.isEnabled = false
        table.alpha = 0.15
        spark.center = view.center
        spark.isHidden = false
        let (start, end) = range(selection)
        job.write(source, lines: Array(lines[selection]), start: start, end: end, progress: { [weak self] value in
            self?.hint.text = "\(value)%"
        }, completion: { [weak self] url in
            guard let self else {
                if let url { try? FileManager.default.removeItem(at: url) }
                return
            }
            self.job = nil
            self.spark.isHidden = true
            self.table.alpha = 1
            self.output = url
            self.titleLabel.text = self.tr("Студия", "Studio")
            self.make.isEnabled = true
            self.listen.isEnabled = self.player != nil
            self.hint.text = url == nil ? self.tr("Ошибка экспорта", "Export failed") : self.tr("Клип готов", "Clip ready")
            if let url {
                self.make.setTitle(self.tr("Поделиться", "Share"), for: .normal)
                self.listen.isEnabled = true
                self.listen.setTitle(self.tr("Пауза", "Pause"), for: .normal)
                self.table.alpha = 0
                self.preview.isHidden = false
                let stream = AVQueuePlayer()
                self.movie = stream
                self.loop = AVPlayerLooper(player: stream, templateItem: AVPlayerItem(url: url))
                self.preview.player = stream
                stream.play()
            }
        })
    }
}

private final class NebulaLyricMovie {
    private let cancelled = DispatchSemaphore(value: 0)
    private enum Failure: Error { case export }
    func cancel() { cancelled.signal() }

    func write(_ source: URL, lines: [(Double, String)], start: Double, end: Double,
               progress: @escaping (Int) -> Void, completion: @escaping (URL?) -> Void) {
        DispatchQueue.global(qos: .userInitiated).async {
            let folder = FileManager.default.temporaryDirectory
            let raw = folder.appendingPathComponent(UUID().uuidString + ".mov")
            let output = folder.appendingPathComponent(UUID().uuidString + ".mp4")
            var success = false
            defer {
                try? FileManager.default.removeItem(at: raw)
                if !success { try? FileManager.default.removeItem(at: output) }
                let result = success ? output : nil
                DispatchQueue.main.async { completion(result) }
            }
            do {
                let audio = AVURLAsset(url: source)
                guard let track = audio.tracks(withMediaType: .audio).first else { return }
                let writer = try AVAssetWriter(outputURL: raw, fileType: .mov)
                let input = AVAssetWriterInput(mediaType: .video, outputSettings: [
                    AVVideoCodecKey: AVVideoCodecType.h264, AVVideoWidthKey: 432, AVVideoHeightKey: 768
                ])
                let adapter = AVAssetWriterInputPixelBufferAdaptor(assetWriterInput: input, sourcePixelBufferAttributes: [
                    kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_32BGRA,
                    kCVPixelBufferWidthKey as String: 432, kCVPixelBufferHeightKey as String: 768,
                    kCVPixelBufferCGImageCompatibilityKey as String: true,
                    kCVPixelBufferCGBitmapContextCompatibilityKey as String: true
                ])
                guard writer.canAdd(input) else { return }
                writer.add(input)
                guard writer.startWriting() else { return }
                defer { if writer.status == .writing { writer.cancelWriting() } }
                writer.startSession(atSourceTime: .zero)
                guard let pool = adapter.pixelBufferPool else { return }
                let count = Int(ceil((end - start) * 24))
                var current = 0
                for frame in 0..<count {
                    let until = CACurrentMediaTime() + 10
                    while !input.isReadyForMoreMediaData {
                        if self.cancelled.wait(timeout: .now() + .milliseconds(5)) == .success || writer.status != .writing || CACurrentMediaTime() > until { return }
                    }
                    guard self.cancelled.wait(timeout: .now()) == .timedOut else { return }
                    let time = start + Double(frame) / 24
                    while current + 1 < lines.count && time >= lines[current + 1].0 { current += 1 }
                    let next = current + 1 < lines.count ? lines[current + 1].0 : end
                    let fraction = (time-lines[current].0) / max(0.01,next-lines[current].0)
                    try autoreleasepool {
                        var buffer: CVPixelBuffer?
                        guard CVPixelBufferPoolCreatePixelBuffer(nil, pool, &buffer) == kCVReturnSuccess, let buffer else { throw Failure.export }
                        try self.draw(buffer, text: lines[current].1, fraction: CGFloat(fraction), progress: CGFloat(frame)/CGFloat(max(1,count-1)))
                        if !adapter.append(buffer, withPresentationTime: CMTime(value: Int64(frame), timescale: 24)) { throw Failure.export }
                    }
                    if frame % 3 == 0 { DispatchQueue.main.async { progress(frame * 90 / count) } }
                }
                input.markAsFinished()
                let done = DispatchSemaphore(value: 0)
                writer.finishWriting { done.signal() }
                guard done.wait(timeout: .now() + 30) == .success, writer.status == .completed else { return }
                let video = AVURLAsset(url: raw)
                let mix = AVMutableComposition()
                guard let base = video.tracks(withMediaType: .video).first,
                      let picture = mix.addMutableTrack(withMediaType: .video, preferredTrackID: kCMPersistentTrackID_Invalid),
                      let sound = mix.addMutableTrack(withMediaType: .audio, preferredTrackID: kCMPersistentTrackID_Invalid) else { return }
                let duration = CMTime(seconds: end-start, preferredTimescale: 600)
                try picture.insertTimeRange(CMTimeRange(start: .zero, duration: duration), of: base, at: .zero)
                try sound.insertTimeRange(CMTimeRange(start: CMTime(seconds: start, preferredTimescale: 600), duration: duration), of: track, at: .zero)
                guard let export = AVAssetExportSession(asset: mix, presetName: AVAssetExportPresetHighestQuality) else { return }
                export.outputURL = output
                export.outputFileType = .mp4
                export.exportAsynchronously { done.signal() }
                let timeout = CACurrentMediaTime() + 90
                while done.wait(timeout: .now() + .milliseconds(200)) == .timedOut {
                    if self.cancelled.wait(timeout: .now()) == .success || CACurrentMediaTime() > timeout { export.cancelExport(); return }
                    let percent = 90 + Int(export.progress * 10)
                    DispatchQueue.main.async { progress(percent) }
                }
                success = export.status == .completed
            } catch { return }
        }
    }

    private func draw(_ buffer: CVPixelBuffer, text: String, fraction: CGFloat, progress: CGFloat) throws {
        CVPixelBufferLockBaseAddress(buffer, [])
        defer { CVPixelBufferUnlockBaseAddress(buffer, []) }
        let space = CGColorSpaceCreateDeviceRGB()
        guard let ctx = CGContext(data: CVPixelBufferGetBaseAddress(buffer), width: 432, height: 768, bitsPerComponent: 8,
                                  bytesPerRow: CVPixelBufferGetBytesPerRow(buffer), space: space,
                                  bitmapInfo: CGBitmapInfo.byteOrder32Little.rawValue | CGImageAlphaInfo.premultipliedFirst.rawValue) else { throw Failure.export }
        ctx.translateBy(x: 0, y: 768)
        ctx.scaleBy(x: 1, y: -1)
        UIGraphicsPushContext(ctx)
        defer { UIGraphicsPopContext() }
        let colors = [UIColor(red: 0.47, green: 0.33, blue: 0.65, alpha: 1).cgColor, UIColor(red: 0.07, green: 0.09, blue: 0.16, alpha: 1).cgColor]
        if let gradient = CGGradient(colorsSpace: space, colors: colors as CFArray, locations: [0,1]) {
            let center = CGPoint(x: 75 + 280 * progress, y: 260 + 200 * progress)
            ctx.drawRadialGradient(gradient, startCenter: center, startRadius: 0, endCenter: center, endRadius: 420, options: [.drawsAfterEndLocation])
        }
        let style = NSMutableParagraphStyle()
        style.alignment = .center
        let caption = NSMutableAttributedString(string: text, attributes: [.font: UIFont.boldSystemFont(ofSize: 32), .foregroundColor: UIColor.white.withAlphaComponent(0.43), .paragraphStyle: style])
        let lit = text.prefix(min(text.count, max(0,Int(ceil(CGFloat(text.count) * fraction)))))
        let glow = NSShadow()
        glow.shadowColor = UIColor.white.withAlphaComponent(0.64)
        glow.shadowBlurRadius = 9
        caption.addAttributes([.foregroundColor: UIColor.white, .shadow: glow], range: NSRange(location: 0, length: lit.utf16.count))
        let height = min(530,caption.boundingRect(with: CGSize(width: 368,height: 540), options: [.usesLineFragmentOrigin, .usesFontLeading], context: nil).height.rounded(.up))
        caption.draw(in: CGRect(x: 32, y: 384-height/2, width: 368, height: height+3))
        ctx.setFillColor(UIColor.white.withAlphaComponent(0.3).cgColor)
        ctx.fill(CGRect(x: 42, y: 672, width: 348, height: 3))
        ctx.setFillColor(UIColor.white.cgColor)
        ctx.fill(CGRect(x: 42, y: 672, width: 348*progress, height: 3))
        ("NebulaGram" as NSString).draw(in: CGRect(x: 0,y: 710,width: 432,height: 28), withAttributes: [.font: UIFont.boldSystemFont(ofSize: 14),.foregroundColor: UIColor.white,.paragraphStyle: style])
    }
}
