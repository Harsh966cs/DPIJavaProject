# Troubleshooting Guide - DPI Engine Java

## Common Issues and Solutions

### Compilation Issues

#### Issue: "javac: command not found"

**Symptoms:**
```
javac: command not found
```

**Cause:** Java Development Kit (JDK) is not installed or not in PATH

**Solution:**
1. Install JDK 11 or later
   - Windows: Download from oracle.com, installer sets up PATH
   - Mac: `brew install openjdk@11`
   - Linux (Ubuntu): `sudo apt-get install openjdk-11-jdk`

2. Verify installation:
   ```bash
   javac -version
   java -version
   ```

3. Set JAVA_HOME (if needed):
   ```bash
   # Windows
   set JAVA_HOME=C:\Program Files\Java\jdk-11

   # Linux/Mac
   export JAVA_HOME=/usr/libexec/java_home -v 11
   ```

#### Issue: "error: package com.dpi.model does not exist"

**Cause:** Classpath or source path is incorrect

**Solution:**
1. Ensure source files exist:
   ```bash
   ls src/main/java/com/dpi/model/*.java
   ```

2. Use correct sourcepath:
   ```bash
   javac -d bin -sourcepath src/main/java $(find src/main/java -name "*.java")
   ```

3. Or use Maven:
   ```bash
   mvn clean compile
   ```

#### Issue: Maven build fails

**Symptoms:**
```
[ERROR] COMPILATION ERROR
[ERROR] error: does not override abstract method
```

**Solution:**
1. Check Java version:
   ```bash
   java -version
   ```
   Must be 11 or later

2. Clean and rebuild:
   ```bash
   mvn clean compile
   ```

3. Update Maven cache:
   ```bash
   mvn clean -U compile
   ```

---

### Runtime Issues

#### Issue: "Cannot find file: input.pcap"

**Symptoms:**
```
Failed to open input file: input.pcap
```

**Cause:** Input file doesn't exist or wrong path

**Solution:**
1. Verify file exists:
   ```bash
   ls -la input.pcap
   ```

2. Use absolute path:
   ```bash
   java -cp bin com.dpi.SimpleDPIMain /full/path/to/input.pcap output.pcap
   ```

3. Check current directory:
   ```bash
   pwd  # On Unix
   cd   # On Windows
   ```

#### Issue: "Failed to open output file: output.pcap"

**Symptoms:**
```
Failed to open output file: output.pcap
```

**Causes:**
1. Output directory doesn't exist
2. Insufficient permissions
3. Output path is invalid

**Solution:**
1. Create output directory:
   ```bash
   mkdir -p /path/to/output/
   ```

2. Check permissions:
   ```bash
   ls -ld /path/to/output/
   chmod 755 /path/to/output/
   ```

3. Use current directory:
   ```bash
   java -cp bin com.dpi.SimpleDPIMain input.pcap ./output.pcap
   ```

#### Issue: "Exception in thread: OutOfMemoryError: Java heap space"

**Symptoms:**
```
Exception in thread "main" java.lang.OutOfMemoryError: Java heap space
```

**Cause:** Input PCAP file too large for available heap

**Solution:**
1. Increase heap size using -Xmx flag:
   ```bash
   java -Xmx4g -cp bin com.dpi.SimpleDPIMain large.pcap output.pcap
   ```

2. Use multi-threaded version (more efficient):
   ```bash
   java -Xmx2g -cp bin com.dpi.MultiThreadedDPIMain large.pcap output.pcap
   ```

3. Check available system memory:
   ```bash
   # Windows
   wmic OS get TotalVisibleMemorySize

   # Mac/Linux
   free -h
   ```

4. Set appropriate heap:
   - Small PCAP (< 50MB): -Xmx512m
   - Medium PCAP (50-500MB): -Xmx2g
   - Large PCAP (> 500MB): -Xmx4g or -Xmx8g

#### Issue: No packets processed

**Symptoms:**
```
Done processing 0 packets in 100ms
Total Packets: 0
```

**Causes:**
1. PCAP file is empty or corrupted
2. PCAP file format not recognized
3. File not readable

**Solution:**
1. Verify PCAP file:
   ```bash
   tcpdump -r input.pcap | head -5
   ```
   
   Should show packet info. If nothing, file is empty or corrupted.

2. Check file size:
   ```bash
   ls -lh input.pcap
   ```
   
   If < 100 bytes, likely header only.

3. Check magic number:
   ```bash
   # Unix/Mac
   hexdump -C input.pcap | head -1

   # Should show: d4 c3 b2 a1 (little-endian) or a1 b2 c3 d4 (big-endian)
   ```

4. Try with valid PCAP:
   ```bash
   # Download sample PCAP
   # or generate traffic and capture
   sudo tcpdump -i eth0 -w test_capture.pcap -c 100
   ```

#### Issue: "Unknown app: YOUTUBE" when using --block-app

**Cause:** App name not recognized

**Solution:**
1. Check valid app types:
   - UNKNOWN, HTTP, HTTPS, DNS
   - GOOGLE, YOUTUBE, FACEBOOK, TWITTER, INSTAGRAM, TIKTOK
   - GITHUB, TWITCH, NETFLIX, AWS

2. Use correct case:
   ```bash
   # CORRECT (uppercase)
   java -cp bin com.dpi.SimpleDPIMain input.pcap output.pcap --block-app YOUTUBE

   # WRONG (lowercase won't work)
   java -cp bin com.dpi.SimpleDPIMain input.pcap output.pcap --block-app youtube
   ```

3. Check for typos:
   ```bash
   # YOUTUBE (not YOURTUBE)
   # FACEBOOK (not FACEBOOO)
   ```

#### Issue: Slow performance / Low throughput

**Symptoms:**
```
Processed 1000 packets in 30 seconds (33 pkt/sec)
```

Expected: > 10,000 pkt/sec

**Causes:**
1. Using simple version for large file
2. Not enough threads in multi-threaded version
3. Slow disk I/O
4. Low available memory (GC overhead)

**Solution:**
1. Use multi-threaded version:
   ```bash
   java -cp bin com.dpi.MultiThreadedDPIMain input.pcap output.pcap
   ```

2. Increase thread count:
   ```bash
   java -cp bin com.dpi.MultiThreadedDPIMain input.pcap output.pcap \
       --lbs 8 --fps 8
   ```

3. Use SSD if available:
   - Network drives (NFS, SMB) are slow
   - Use local disk for input and output

4. Check system resources:
   ```bash
   # Linux
   top -d 1

   # Mac
   Activity Monitor

   # Windows
   Task Manager
   ```

5. Enable performance mode:
   ```bash
   # Linux - disable power saving
   sudo cpupower frequency-set -g performance
   ```

---

### Output Issues

#### Issue: Output PCAP file is empty or very small

**Symptom:**
```
ls -lh output.pcap
# Shows very small size (< original input)
```

**Causes:**
1. All packets were blocked by rules
2. No forwarding happened
3. Output writer crashed silently

**Solution:**
1. Check statistics:
   ```
   Forwarded: 0
   Dropped: 500
   ```
   
   If so, rules are too strict, relax them.

2. Run without blocking rules first:
   ```bash
   java -cp bin com.dpi.SimpleDPIMain input.pcap output_test.pcap
   # No blocking rules
   ```

3. Compare outputs:
   ```bash
   ls -lh output_test.pcap output.pcap
   ```

4. Verify output file:
   ```bash
   tcpdump -r output.pcap | wc -l
   ```

#### Issue: "ERROR: output.pcap is not a valid PCap file"

**Cause:** Output file was corrupted or incomplete

**Solution:**
1. Check file header:
   ```bash
   hexdump -C output.pcap | head -3
   ```
   
   Should show: `d4 c3 b2 a1` (magic number)

2. Ensure program completed:
   ```
   Look for: "Processing completed in XXXms"
   ```

3. Verify disk space:
   ```bash
   # Check free space
   df -h .

   # Output can be larger than input if packets are uncompressed
   du -sh input.pcap output.pcap
   ```

#### Issue: Packet loss / Missing packets in output

**Symptom:**
```
Input packets: 1000
Output packets: 500
(Without blocking rules, these should be equal)
```

**Cause:**
1. Packets are being dropped due to parser errors
2. Output writer lag in multi-threaded version
3. File not flushed completely

**Solution:**
1. Check for warnings in console output
2. Run simple version to eliminate threading issues:
   ```bash
   java -cp bin com.dpi.SimpleDPIMain input.pcap output.pcap
   ```

3. Verify packet count:
   ```bash
   tcpdump -r input.pcap | wc -l
   tcpdump -r output.pcap | wc -l
   ```

4. Check for TCP/IP errors in input:
   ```bash
   tcpdump -r input.pcap "tcp or udp" | wc -l
   ```

---

### Threading Issues (Multi-threaded Version)

#### Issue: "Thread pool rejected task" or queue overflow

**Symptoms:**
```
java.util.concurrent.RejectedExecutionException
```

**Cause:**
1. Queue capacity too small
2. Output writer too slow
3. Too many threads competing

**Solution:**
1. Reduce --fps or --lbs values:
   ```bash
   # Instead of --lbs 16 --fps 16, try:
   java -cp bin com.dpi.MultiThreadedDPIMain input.pcap output.pcap \
       --lbs 4 --fps 4
   ```

2. Increase memory:
   ```bash
   java -Xmx4g -cp bin com.dpi.MultiThreadedDPIMain input.pcap output.pcap
   ```

3. Modify ThreadSafeQueue capacity in code (advanced):
   ```java
   // In MultiThreadedDPIEngine.java
   ThreadSafeQueue<Packet> outputQueue = new ThreadSafeQueue<>(50000);  // Increase from 10000
   ```

#### Issue: Multi-threaded slower than simple version

**Symptoms:**
```
Multi-threaded: 50 sec
Simple version: 30 sec
(for same file)
```

**Cause:**
1. File too small (I/O dominant, threading overhead)
2. Too many threads (contention)
3. Output writer bottleneck

**Solution:**
1. For small files, use simple version:
   ```bash
   # If < 50MB
   java -cp bin com.dpi.SimpleDPIMain input.pcap output.pcap
   ```

2. For large files, reduce threads:
   ```bash
   # Start with --lbs 2 --fps 2
   java -cp bin com.dpi.MultiThreadedDPIMain input.pcap output.pcap \
       --lbs 2 --fps 2
   ```

3. Profile execution:
   ```bash
   # Use time command
   time java -cp bin com.dpi.MultiThreadedDPIMain input.pcap output.pcap
   ```

#### Issue: Inconsistent results between runs

**Symptoms:**
```
Run 1: 500 YouTube packets
Run 2: 498 YouTube packets  # Different!
```

**Cause:**
This should NOT happen - DPI decisions are deterministic

If it does:
1. Output writer incomplete (some packets not flushed)
2. Threading race condition
3. Corrupted input PCAP

**Solution:**
1. Check for "Processing completed" message
2. Add delay before checking statistics:
   ```java
   Thread.sleep(2000);  // Wait for all writes
   ```

3. Run simple version to isolate:
   ```bash
   java -cp bin com.dpi.SimpleDPIMain input.pcap output.pcap
   ```

---

### Platform-Specific Issues

#### Windows

**Issue: Script execution error in PowerShell**

**Solution:**
```powershell
# Run directly
java -cp bin com.dpi.SimpleDPIMain input.pcap output.pcap

# Or use build.bat
build.bat com.dpi.SimpleDPIMain input.pcap output.pcap
```

**Issue: Path backslashes cause issues**

**Solution:**
```bash
# Use forward slashes (Java accepts them on Windows)
java -cp bin com.dpi.SimpleDPIMain C:/path/to/input.pcap C:/path/to/output.pcap

# Or use quotes for paths with spaces
java -cp bin com.dpi.SimpleDPIMain "C:\Program Files\input.pcap" output.pcap
```

#### Mac/Linux

**Issue: "Permission denied" when running build.sh**

**Solution:**
```bash
chmod +x build.sh
./build.sh
```

**Issue: tcpdump requires sudo**

**Solution:**
```bash
# Capture with sudo
sudo tcpdump -i en0 -w capture.pcap

# Run DPI normally (doesn't need root)
java -cp bin com.dpi.SimpleDPIMain capture.pcap output.pcap
```

---

## Debug Mode

### Enable verbose output

Modify SimpleDPIEngine or MultiThreadedDPIEngine to add debug logging:

```java
// In SimpleDPIEngine.processPacket()
System.out.println("[DEBUG] Processing: " + tuple);
if (flow.getSni() != null) {
    System.out.println("[DEBUG] SNI: " + flow.getSni());
}
System.out.println("[DEBUG] Blocked: " + flow.isBlocked());
```

### Check intermediate files

```bash
# After blocking YouTube only, check output size
java -cp bin com.dpi.SimpleDPIMain input.pcap test1.pcap --block-app YOUTUBE
ls -lh test1.pcap

# After blocking YouTube and Facebook
java -cp bin com.dpi.SimpleDPIMain input.pcap test2.pcap \
    --block-app YOUTUBE --block-app FACEBOOK
ls -lh test2.pcap

# test2 should be smaller than test1
```

### Verify PCAP integrity

```bash
# Full packet dump
tcpdump -r output.pcap

# Summary statistics
tcpdump -r output.pcap | tail -5

# Filter by protocol
tcpdump -r output.pcap "tcp port 443" | wc -l
```

---

## Performance Profiling

### Measure throughput

```bash
time java -cp bin com.dpi.SimpleDPIMain input.pcap output.pcap
# Look at "real" time

# Calculate packets/sec
echo "scale=0; 1000000 / <milliseconds>" | bc
```

### Monitor during execution

```bash
# Terminal 1: Run engine
java -cp bin com.dpi.MultiThreadedDPIEngine input.pcap output.pcap

# Terminal 2: Monitor (Linux)
watch -n 1 'ps aux | grep java'

# Or check memory (Mac/Linux)
lsof -p <PID> | grep VSIZE

# Or use
jps -lvm  # Lists Java processes with memory
```

---

## Getting Help

1. **Check output carefully:**
   - Look for error messages
   - Note packet counts and application breakdown
   - Verify output file is valid

2. **Simplify to isolate:**
   - Use simple version first
   - Disable blocking rules
   - Use smaller test file

3. **Verify prerequisites:**
   - Java version: `java -version` (must be 11+)
   - PCAP file valid: `tcpdump -r input.pcap`
   - Disk space available: `df -h`

4. **Review documentation:**
   - README.md - Feature usage
   - QUICKSTART.md - Common tasks
   - ARCHITECTURE.md - Technical details

