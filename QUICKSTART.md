# Quick Start Guide - DPI Engine Java

## 5-Minute Setup

### 1. Download/Obtain PCAP File

You'll need a network capture file. Options:

```bash
# Use Wireshark to capture traffic (on Linux/Mac)
sudo tcpdump -i eth0 -w mytraffic.pcap -n

# Wait a few seconds...
^C

# Now you have mytraffic.pcap with network traffic
```

**Or download a sample PCAP:**
- [Wireshark Sample Captures](https://wiki.wireshark.org/SampleCaptures)
- Use any `.pcap` file

### 2. Build the Project

**Option A: Using Maven (recommended)**

```bash
cd dpi-engine-java
mvn clean package
```

This creates:
- `target/classes/` - Compiled classes
- `target/dpi-engine-simple.jar` - Executable JAR

**Option B: Manual Compilation**

```bash
cd dpi-engine-java

# Create output directory
mkdir -p bin

# Compile all Java files
javac -d bin -sourcepath src/main/java $(find src/main/java -name "*.java")

# Your compiled classes are now in bin/
```

### 3. Run Simple Version

```bash
# Using Maven output
java -cp target/classes com.dpi.SimpleDPIMain input.pcap output.pcap

# Using shaded executable JAR
java -jar target/dpi-engine-simple.jar input.pcap output.pcap

# Using manual compilation
java -cp bin com.dpi.SimpleDPIMain input.pcap output.pcap
```

### Windows Quick Run (PowerShell)

```powershell
cd d:\JavaProject\dpi-engine-java
mvn clean package
java -jar target/dpi-engine-simple.jar .\input.pcap .\output.pcap
```

Notes:
- Input file must exist, for example: `.\input.pcap`
- Only classic `.pcap` is supported (not `.pcapng`)

**Output:**
```
╔══════════════════════════════════════════════════════════════╗
║          DPI ENGINE v1.0 - Simple/Single-threaded             ║
║                                                              ║
║  Input:  input.pcap
║  Output: output.pcap
╚══════════════════════════════════════════════════════════════╝

[SimpleDPIEngine] Processing packets...
[SimpleDPIEngine] Done processing 1000 packets in 1234ms

╔══════════════════════════════════════════════════════════════╗
║              DPI ENGINE v1.0 (Simple/Single-threaded)         ║
║                      PROCESSING REPORT
...
```

### 4. Run Multi-threaded Version

```bash
java -cp target/classes com.dpi.MultiThreadedDPIMain input.pcap output.pcap

# Or with custom thread counts
java -cp target/classes com.dpi.MultiThreadedDPIMain input.pcap output.pcap \
    --lbs 4 --fps 4
```

### 5. Test with Blocking Rules

```bash
# Block YouTube
java -cp target/classes com.dpi.SimpleDPIMain input.pcap output.pcap \
    --block-app YOUTUBE

# Block multiple apps
java -cp target/classes com.dpi.SimpleDPIMain input.pcap output.pcap \
    --block-app YOUTUBE \
    --block-app FACEBOOK \
    --block-app TIKTOK

# Block specific domain
java -cp target/classes com.dpi.SimpleDPIMain input.pcap output.pcap \
    --block-domain facebook

# Block by IP
java -cp target/classes com.dpi.SimpleDPIMain input.pcap output.pcap \
    --block-ip 192.168.1.50

# Combination
java -cp target/classes com.dpi.SimpleDPIMain input.pcap output.pcap \
    --block-app YOUTUBE \
    --block-ip 192.168.1.50 \
    --block-domain tiktok
```

### 6. Verify Output

```bash
# Check if output PCAP is valid
tcpdump -r output.pcap | head -10

# Compare packet count
echo "Original packets:"
tcpdump -r input.pcap | wc -l

echo "Output packets:"
tcpdump -r output.pcap | wc -l

# The difference = dropped/blocked packets
```

---

## Troubleshooting

### "File not found"

```bash
# Make sure you have the input file
ls -la input.pcap

# Use absolute path if relative path doesn't work
java -cp target/classes com.dpi.SimpleDPIMain /full/path/to/input.pcap output.pcap
```

### "No packets processed"

```bash
# Verify PCAP file is valid
tcpdump -r input.pcap | head

# If no output, file may be corrupted
```

### "OutOfMemoryError: Java heap space"

```bash
# Increase Java heap size for large files
java -Xmx4g -cp target/classes com.dpi.SimpleDPIMain input.pcap output.pcap

# For multi-threaded
java -Xmx8g -cp target/classes com.dpi.MultiThreadedDPIMain input.pcap output.pcap
```

### Slow performance

For multi-threaded version:

```bash
# If input > 500MB, increase threads
java -cp target/classes com.dpi.MultiThreadedDPIMain input.pcap output.pcap \
    --lbs 8 --fps 8

# If still slow, check CPU usage
# Low CPU = I/O bound, more threads won't help
# High CPU = can add more threads
```

---

## Understanding the Output

### Statistics Report

```
╔══════════════════════════════════════════════════════════════╗
║                      PROCESSING REPORT
╠══════════════════════════════════════════════════════════════╣
║ Total Packets:                77
║ Total Bytes:                5738
║ TCP Packets:                  73
║ UDP Packets:                   4
╠══════════════════════════════════════════════════════════════╣
║ Forwarded:                    69      <- Written to output.pcap
║ Dropped:                       8      <- Blocked by rules
```

### Application Breakdown

```
║                   APPLICATION BREAKDOWN
╠══════════════════════════════════════════════════════════════╣
║ HTTPS                39  50.6% ##########
║ Unknown              16  20.8% ####
║ YouTube               4   5.2% #
║ DNS                   4   5.2% #
║ Facebook              3   3.9%

Key: If YouTube shows in list, traffic WAS captured (not blocked yet)
```

### Detected Domains/SNIs

```
║                   DETECTED DOMAINS/SNIs
╠══════════════════════════════════════════════════════════════╣
║  - www.youtube.com                                             4
║  - www.facebook.com                                            3
║  - www.google.com                                              2
║  - github.com                                                  1

These domains were detected in HTTPS connections
```

---

## Next Steps

1. **Read the docs:** See `README.md` for full documentation
2. **Understand architecture:** See `ARCHITECTURE.md` for deep dive
3. **Try different options:**
   - Different blocking combinations
   - Different thread counts
   - Larger PCAP files
4. **Extend the code:**
   - Add new app types in `AppType.java`
   - Add new blocking rules in `RuleManager.java`
   - Add persistent configuration

---

## Common Use Cases

### 1. Capture and Filter YouTube Traffic

```bash
# Capture traffic
sudo tcpdump -i eth0 -w capture.pcap

# Block YouTube
java -cp target/classes com.dpi.SimpleDPIMain capture.pcap filtered.pcap \
    --block-app YOUTUBE

# Compare sizes
ls -lh capture.pcap filtered.pcap
```

### 2. Generate Report

```bash
# Run with no blocking rules - just classify
java -cp target/classes com.dpi.SimpleDPIMain capture.pcap output.pcap

# Read console output for app breakdown
# Save to file
java -cp target/classes com.dpi.SimpleDPIMain capture.pcap output.pcap 2>&1 | tee report.txt
```

### 3. Block Suspicious IPs

```bash
# Block specific source IP
java -cp target/classes com.dpi.SimpleDPIMain capture.pcap output.pcap \
    --block-ip 192.168.1.99
```

### 4. Block All Streaming Services

```bash
java -cp target/classes com.dpi.SimpleDPIMain capture.pcap output.pcap \
    --block-app YOUTUBE \
    --block-app NETFLIX \
    --block-app TWITCH
```

---

## Performance Tips

**For Speed:**
```bash
# Multi-threaded is faster for large files
java -cp target/classes com.dpi.MultiThreadedDPIMain large.pcap output.pcap
```

**For Memory:**
```bash
# Simple version uses less RAM
java -cp target/classes com.dpi.SimpleDPIMain small.pcap output.pcap
```

**For Accuracy:**
```bash
# Simple version is easier to debug
# Multi-threaded version is faster
# Results should be identical
```

---

## Questions?

1. Check `README.md` for detailed documentation
2. Check `ARCHITECTURE.md` for technical deep dive
3. Review source code comments in `src/main/java/`
4. Common issues:
   - Invalid PCAP file → use `tcpdump -r` to verify
   - Memory issues → increase `-Xmx` flag
   - Slow processing → use multi-threaded version

---

Happy packet filtering! 🚀
