# 临时脚本：合成「提示条移到顶部」方案对比图，可删除
Add-Type -AssemblyName System.Drawing
$src = 'D:\an\dsh-data\skill-project\docs\shots\detail.png'
$out = 'D:\an\dsh-data\skill-project\docs\design\toast-top-proposal.png'
$im = [System.Drawing.Image]::FromFile($src)
$w = $im.Width; $h = $im.Height
Write-Output ("base size: {0}x{1}" -f $w, $h)

$scale = 0.55
$sw = [int]($w * $scale); $sh = [int]($h * $scale)
$gap = 70; $top = 150; $bottom = 130
$W = $sw * 2 + $gap * 3
$H = $top + $sh + $bottom
$bmp = New-Object System.Drawing.Bitmap($W, $H)
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
$g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAliasGridFit
$g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
$g.Clear([System.Drawing.Color]::FromArgb(255, 255, 255, 255))

$fontTitle = New-Object System.Drawing.Font('Microsoft YaHei', 27, [System.Drawing.FontStyle]::Bold)
$fontLabel = New-Object System.Drawing.Font('Microsoft YaHei', 19, [System.Drawing.FontStyle]::Bold)
$fontNote  = New-Object System.Drawing.Font('Microsoft YaHei', 15)
$fontToast = New-Object System.Drawing.Font('Microsoft YaHei', (13 * 3 * $scale), [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
$dark  = [System.Drawing.Color]::FromArgb(255, 17, 24, 39)
$gray  = [System.Drawing.Color]::FromArgb(255, 107, 114, 128)
$brand = [System.Drawing.Color]::FromArgb(255, 79, 70, 229)
$ok    = [System.Drawing.Color]::FromArgb(255, 34, 197, 94)
$red   = [System.Drawing.Color]::FromArgb(255, 220, 38, 38)
$brushDark = New-Object System.Drawing.SolidBrush($dark)
$brushGray = New-Object System.Drawing.SolidBrush($gray)
$brushBrand = New-Object System.Drawing.SolidBrush($brand)
$brushWhite = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::White)

$g.DrawString('提示条位置调整方案：底部 → 顶部（全局生效，样式不变）', $fontTitle, $brushDark, $gap, 36)
$g.DrawString('黑色胶囊提示（复制 / 发布 / 报错等所有轻提示）统一移到页面顶部；确认类弹窗位置不变。', $fontNote, $brushGray, $gap, 88)

function Draw-Toast($g, $cx, $ty, $scale, $font) {
    $text = '已复制 Markdown 全文'
    $ts = $g.MeasureString($text, $font)
    $padX = 16 * $scale; $padY = 10 * $scale; $dot = 6 * $scale; $dotGap = 8 * $scale
    $pw = $padX * 2 + $dot + $dotGap + $ts.Width
    $ph = [Math]::Max($padY * 2 + $ts.Height, $dot + $padY * 2)
    $px = $cx - $pw / 2
    $r = 12 * $scale
    $path = New-Object System.Drawing.Drawing2D.GraphicsPath
    $path.AddArc($px, $ty, $r * 2, $r * 2, 180, 90)
    $path.AddArc($px + $pw - $r * 2, $ty, $r * 2, $r * 2, 270, 90)
    $path.AddArc($px + $pw - $r * 2, $ty + $ph - $r * 2, $r * 2, $r * 2, 0, 90)
    $path.AddArc($px, $ty + $ph - $r * 2, $r * 2, $r * 2, 90, 90)
    $path.CloseFigure()
    $g.FillPath($brushDark, $path)
    $g.FillEllipse((New-Object System.Drawing.SolidBrush($ok)), $px + $padX, $ty + ($ph - $dot) / 2, $dot, $dot)
    $g.DrawString($text, $font, $brushWhite, $px + $padX + $dot + $dotGap, $ty + ($ph - $ts.Height) / 2)
    return @($px, $ty, $pw, $ph)
}

# 左：现状（提示条在底部，遮挡操作栏）
$x1 = $gap
$g.DrawImage($im, $x1, $top, $sw, $sh)
$penFrame = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(255, 226, 229, 235), 2)
$g.DrawRectangle($penFrame, $x1, $top, $sw, $sh)
$t = Draw-Toast $g ($x1 + $sw / 2) ($top + $sh - 28 * $scale - 40 * $scale) $scale $fontToast
$penRed = New-Object System.Drawing.Pen($red, 3)
$penRed.DashStyle = [System.Drawing.Drawing2D.DashStyle]::Dash
$g.DrawRectangle($penRed, $t[0] - 10, $t[1] - 10, $t[2] + 20, $t[3] + 20)
$g.DrawString('现状：提示在底部，容易被忽略 / 遮挡按钮', $fontLabel, (New-Object System.Drawing.SolidBrush($red)), $x1, $top + $sh + 22)

# 右：方案（提示条在顶部）
$x2 = $gap * 2 + $sw
$g.DrawImage($im, $x2, $top, $sw, $sh)
$g.DrawRectangle($penFrame, $x2, $top, $sw, $sh)
$t2 = Draw-Toast $g ($x2 + $sw / 2) ($top + 95 * $scale) $scale $fontToast
$penBrand = New-Object System.Drawing.Pen($brand, 3)
$g.DrawRectangle($penBrand, $t2[0] - 10, $t2[1] - 10, $t2[2] + 20, $t2[3] + 20)
$g.DrawString('方案：提示在状态栏正下方，不压按钮行', $fontLabel, $brushBrand, $x2, $top + $sh + 22)

# 中间箭头
$ay = $top + $sh / 2
$penArrow = New-Object System.Drawing.Pen($brand, 6)
$penArrow.EndCap = [System.Drawing.Drawing2D.LineCap]::ArrowAnchor
$g.DrawLine($penArrow, $x1 + $sw + 8, $ay, $x2 - 8, $ay)

$g.DrawString('说明：仅改位置与入场方向（顶部滑入），颜色 / 圆角 / 文案 / 1.8 秒自动消失均保持不变；所有页面统一生效。', $fontNote, $brushGray, $gap, $top + $sh + 66)

$g.Dispose()
$bmp.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose(); $im.Dispose()
Write-Output ("saved: {0} ({1}x{2})" -f $out, $W, $H)
