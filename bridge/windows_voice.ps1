$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Speech
$voice = [System.Speech.Synthesis.SpeechSynthesizer]::new()
$buffer = [System.IO.MemoryStream]::new()
try {
    $text = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String([Console]::ReadLine()))
    $chinese = $voice.GetInstalledVoices() |
        Where-Object { $_.Enabled -and $_.VoiceInfo.Culture.Name -eq 'zh-CN' } |
        Sort-Object { $_.VoiceInfo.Name -ne 'Microsoft Kangkang' } |
        Select-Object -First 1
    if ($chinese) { $voice.SelectVoice($chinese.VoiceInfo.Name) }
    $format = [System.Speech.AudioFormat.SpeechAudioFormatInfo]::new(24000, 'Sixteen', 'Mono')
    $voice.SetOutputToAudioStream($buffer, $format)
    $voice.Speak($text)
    $buffer.WriteTo([Console]::OpenStandardOutput())
} finally {
    $voice.Dispose()
    $buffer.Dispose()
}
