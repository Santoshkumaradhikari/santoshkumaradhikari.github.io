// YouTube: Nepali, Hindi and English videos and live news, played with the YouTube support already inside the app
version = 3

dependencies {
    // Already inside Nepal Stream / CloudStream (used for trailers); only needed to compile.
    "compileOnly"("com.github.teamnewpipe:NewPipeExtractor:v0.26.3")
}

cloudstream {
    description = "Nepali, Hindi and English YouTube: live news, songs, comedy and full movies from official channels. Search any YouTube video."
    authors = listOf("Santosh Adhikari")
    status = 0 // withdrawn: see stream/index.html
    tvTypes = listOf("Live", "Others")
    language = "ne"
    iconUrl = "https://santoshkumaradhikari.com.np/stream/repo/img/youtube.png"
}
