param([string]$Out = 'D:\an\dsh-data\skill-project\docs\shots\ui.txt')
$adb = 'D:\Androidsdk\platform-tools\adb.exe'
& $adb shell uiautomator dump /sdcard/ui.xml | Out-Null
& $adb pull /sdcard/ui.xml 'D:\an\dsh-data\skill-project\docs\shots\ui.xml' | Out-Null
$raw = [System.IO.File]::ReadAllText('D:\an\dsh-data\skill-project\docs\shots\ui.xml', [System.Text.Encoding]::UTF8)
$lines = New-Object System.Collections.Generic.List[string]
$rx = [regex]'text="([^"]*)"[^>]*?class="([^"]*)"[^>]*?clickable="(true|false)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"'
foreach ($m in $rx.Matches($raw)) {
    $t = $m.Groups[1].Value
    $cls = $m.Groups[2].Value -replace '^android\.widget\.', '' -replace '^android\.view\.', ''
    $ck = $m.Groups[3].Value
    if ([string]::IsNullOrWhiteSpace($t)) {
        if ($ck -ne 'true') { continue }
        $t = '<' + $cls + '>'
    }
    $x1 = [int]$m.Groups[4].Value; $y1 = [int]$m.Groups[5].Value
    $x2 = [int]$m.Groups[6].Value; $y2 = [int]$m.Groups[7].Value
    $cx = [int](($x1 + $x2) / 2); $cy = [int](($y1 + $y2) / 2)
    $lines.Add(("{0,-28} {1,-14} ck={2}  tap {3} {4}" -f $t, $cls, $ck, $cx, $cy))
}
[System.IO.File]::WriteAllLines($Out, $lines, (New-Object System.Text.UTF8Encoding($false)))
Write-Output ("wrote " + $lines.Count + " lines")
