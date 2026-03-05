# DPI Engine - Java Implementation

This is a **Java implementation** of a Deep Packet Inspection (DPI) engine. It provides both a simple single-threaded version and a high-performance multi-threaded version.

## Project Structure

```
dpi-engine-java/
├── pom.xml                                    # Maven build configuration
├── src/main/java/com/dpi/
│   ├── SimpleDPIMain.java                    # Simple version entry point
│   ├── MultiThreadedDPIMain.java             # Multi-threaded version entry point
│   ├── model/
│   │   ├── AppType.java                      # Application type enumeration
│   │   ├── FiveTuple.java                    # Network flow identifier
│   │   ├── Flow.java                         # Flow state tracking
│   │   ├── RawPacket.java                    # Raw PCAP packet
│   │   ├── ParsedPacket.java                 # Parsed protocol headers
│   │   └── Packet.java                       # Processed packet
│   ├── core/
│   │   ├── PcapWriter.java                   # Output PCAP file writing
│   │   ├── RuleManager.java                  # Blocking rules
│   │   ├── ConnectionTracker.java            # Flow and statistics tracking
│   │   └── ThreadSafeQueue.java              # Multi-threaded packet queue
│   ├── parser/
│   │   ├── PcapReader.java                   # PCAP file reading
│   │   └── PacketParser.java                 # Protocol parsing (Ethernet, IP, TCP/UDP)
│   ├── extraction/
│   │   └── SNIExtractor.java                 # TLS SNI & HTTP Host extraction
│   └── engine/
│       ├── SimpleDPIEngine.java              # Single-threaded engine
│       ├── MultiThreadedDPIEngine.java       # Multi-threaded orchestrator
│       ├── LoadBalancer.java                 # Load balancer thread
│       └── FastPath.java                     # Fast path processing thread
└── README.md
```

## Building

### With Maven

```bash
# Compile
mvn clean compile

# Package
mvn clean package

# Run simple version
java -cp target/classes com.dpi.SimpleDPIMain input.pcap output.pcap

# Run simple version (executable JAR)
java -jar target/dpi-engine-simple.jar input.pcap output.pcap

# Run multi-threaded version
java -cp target/classes com.dpi.MultiThreadedDPIMain input.pcap output.pcap
```

Windows PowerShell quick run:

```powershell
cd d:\JavaProject\dpi-engine-java
mvn clean package
java -jar target/dpi-engine-simple.jar .\input.pcap .\output.pcap
```

Note: this project reads classic `.pcap` files (not `.pcapng`).

### Manual Compilation

```bash
# Compile all classes
javac -d bin -sourcepath src/main/java src/main/java/com/dpi/**/*.java

# Run simple version
java -cp bin com.dpi.SimpleDPIMain input.pcap output.pcap

# Run multi-threaded version
java -cp bin com.dpi.MultiThreadedDPIMain input.pcap output.pcap
```

## Usage

### Simple Version (Single-threaded)

```bash
java -cp bin com.dpi.SimpleDPIMain <input.pcap> <output.pcap> [options]
```

**Options:**
- `--block-app <app>` - Block application (YOUTUBE, FACEBOOK, TWITTER, etc.)
- `--block-ip <ip>` - Block source IP address
- `--block-domain <domain>` - Block domain (substring match)

**Examples:**

```bash
# No filtering, just read and write
java -cp bin com.dpi.SimpleDPIMain capture.pcap output.pcap

# Block YouTube and Facebook
java -cp bin com.dpi.SimpleDPIMain capture.pcap output.pcap \
    --block-app YOUTUBE --block-app FACEBOOK

# Block specific IP and domain
java -cp bin com.dpi.SimpleDPIMain capture.pcap output.pcap \
    --block-ip 192.168.1.50 --block-domain tiktok
```

### Multi-threaded Version (High Performance)

```bash
java -cp bin com.dpi.MultiThreadedDPIMain <input.pcap> <output.pcap> [options]
```

**Options:**
- `--lbs <n>` - Number of load balancer threads (default: 2)
- `--fps <n>` - Number of fast path threads per load balancer (default: 2)
- `--block-app <app>` - Block application
- `--block-ip <ip>` - Block source IP
- `--block-domain <domain>` - Block domain

**Examples:**

```bash
# Multi-threaded with defaults (2 LBs × 2 FPs = 4 threads)
java -cp bin com.dpi.MultiThreadedDPIMain capture.pcap output.pcap

# More threads for large captures
java -cp bin com.dpi.MultiThreadedDPIMain capture.pcap output.pcap \
    --lbs 4 --fps 4

# With blocking rules
java -cp bin com.dpi.MultiThreadedDPIMain capture.pcap output.pcap \
    --lbs 4 --fps 4 \
    --block-app YOUTUBE --block-domain facebook
```

## How It Works

### 1. PCAP Reading

The `PcapReader` reads network packets from PCAP files (typically from Wireshark):

```
PCAP File Format:
┌─────────────────────┐
│ Global Header (24B) │ ← Magic, version, snaplen
├─────────────────────┤
│ Packet Header (16B) │ ← Timestamp, length
│ Packet Data (var)   │ ← Actual bytes
├─────────────────────┤
│ Packet Header (16B) │
│ Packet Data (var)   │
└─────────────────────┘
```

### 2. Protocol Parsing

The `PacketParser` extracts protocol headers in layers:

```
Packet Structure:
┌─────────────────────────────────────┐
│ Ethernet Header (14 bytes)          │
│ ┌─────────────────────────────────┐ │
│ │ IPv4 Header (20 bytes)          │ │
│ │ ┌─────────────────────────────┐ │ │
│ │ │ TCP/UDP Header (8-20 bytes) │ │ │
│ │ │ ┌─────────────────────────┐ │ │ │
│ │ │ │ Payload (TLS, HTTP)     │ │ │ │
│ │ │ └─────────────────────────┘ │ │ │
│ │ └─────────────────────────────┘ │ │
│ └─────────────────────────────────┘ │
└─────────────────────────────────────┘
```

### 3. Flow Identification (5-Tuple)

Each connection is uniquely identified by:

| Field | Example |
|-------|---------|
| Source IP | 192.168.1.100 |
| Dest IP | 172.217.14.206 |
| Source Port | 54321 |
| Dest Port | 443 |
| Protocol | TCP (6) |

### 4. SNI Extraction (Deep Inspection)

For HTTPS traffic (port 443), the `SNIExtractor` extracts the Server Name Indication from the TLS Client Hello:

```
TLS Client Hello Structure:
Content Type: 0x16 (Handshake)
├── Version: TLS 1.2
├── Random: [32 bytes]
├── Cipher Suites: [list]
└── Extensions:
    └── SNI Extension (Type 0x0000):
        └── Server Name: "www.youtube.com" ← EXTRACTED!
```

**Key Insight:** The domain is in plaintext before encryption!

### 5. Application Classification

Once SNI is extracted, it's mapped to an application type:

- 🎥 YouTube → `AppType.YOUTUBE`
- 📘 Facebook → `AppType.FACEBOOK`
- 🐦 Twitter → `AppType.TWITTER`
- 📱 TikTok → `AppType.TIKTOK`
- 🔧 GitHub → `AppType.GITHUB`
- etc.

### 6. Rule Checking

For each flow, rules are checked in order:

```
Is source IP blocked? → YES → DROP
Is app type blocked? → YES → DROP
Does SNI match blocked domain? → YES → DROP
Otherwise → FORWARD to output
```

### 7. Multi-threaded Processing (v2.0)

The multi-threaded version uses a pipeline:

```
                    ┌─────────────────┐
                    │  Reader Thread  │
                    │  (reads PCAP)   │
                    └────────┬────────┘
                             │
              ┌──────────────┴──────────────┐
              ▼                             ▼
    ┌─────────────────┐           ┌─────────────────┐
    │  LB0 Thread     │           │  LB1 Thread     │
    │  (Load Balance) │           │  (Load Balance) │
    └────────┬────────┘           └────────┬────────┘
             │                             │
      ┌──────┴──────┐               ┌──────┴──────┐
      ▼             ▼               ▼             ▼
   ┌────────┐  ┌────────┐      ┌────────┐  ┌────────┐
   │FP0     │  │FP1     │      │FP2     │  │FP3     │
   │(Fast   │  │(Fast   │      │(Fast   │  │(Fast   │
   │Path)   │  │Path)   │      │Path)   │  │Path)   │
   └───┬────┘  └───┬────┘      └───┬────┘  └───┬────┘
       │            │              │            │
       └────────────┴──────────────┴────────────┘
                    │
                    ▼
       ┌────────────────────────┐
       │  Output Queue          │
       └───────────┬────────────┘
                   │
                   ▼
       ┌────────────────────────┐
       │  Output Writer Thread  │
       │  (writes to PCAP)      │
       └────────────────────────┘
```

**Advantages:**
- Consistent hashing ensures same flow → same FP
- All packets of a connection processed in order
- Parallel processing on multi-core systems

## Key Classes

### AppType.java
Enumeration of identified applications (YouTube, Facebook, Twitter, etc.)

### FiveTuple.java
Represents a network connection with source/destination IP, ports, and protocol.

### Flow.java
Tracks state of a connection including SNI, app type, packet count, and block status.

### PcapReader.java
Reads PCAP files, parses headers, returns raw packets.

### PacketParser.java
Extracts protocol fields from raw bytes (Ethernet → IP → TCP/UDP → Payload).

### SNIExtractor.java
Extracts domain names from TLS Client Hello and HTTP Host headers.

### RuleManager.java
Manages and applies blocking rules (by IP, app type, domain).

### ConnectionTracker.java
Maintains flow state and collects statistics.

### SimpleDPIEngine.java
Single-threaded engine - simpler, easier to understand.

### MultiThreadedDPIEngine.java
High-performance version with load balancers and fast path threads.

### LoadBalancer.java
Distributes packets to fast path threads using consistent hashing.

### FastPath.java
Processes packets: classification, rule checking, output queue.

## Output Example

```
╔══════════════════════════════════════════════════════════════╗
║              DPI ENGINE v2.0 (Multi-threaded)                 ║
║ Load Balancers:  2    FPs per LB:  2    Total FPs:  4        ║
╚══════════════════════════════════════════════════════════════╝

╔══════════════════════════════════════════════════════════════╗
║                      PROCESSING REPORT                        ║
╠══════════════════════════════════════════════════════════════╣
║ Total Packets:                77                              ║
║ Total Bytes:                5738                              ║
║ TCP Packets:                  73                              ║
║ UDP Packets:                   4                              ║
╠══════════════════════════════════════════════════════════════╣
║ Forwarded:                    69                              ║
║ Dropped:                       8                              ║
╠══════════════════════════════════════════════════════════════╣
║                   APPLICATION BREAKDOWN                       ║
╠══════════════════════════════════════════════════════════════╣
║ HTTPS                39  50.6% ##########                     ║
║ Unknown              16  20.8% ####                           ║
║ YouTube               4   5.2% #                              ║
║ DNS                   4   5.2% #                              ║
║ Facebook              3   3.9%                                ║
╠══════════════════════════════════════════════════════════════╣
║                   DETECTED DOMAINS/SNIs                       ║
╠══════════════════════════════════════════════════════════════╣
║  - www.youtube.com                                             4║
║  - www.facebook.com                                            3║
║  - www.google.com                                              2║
║  - github.com                                                  1║
╚══════════════════════════════════════════════════════════════╝
```

## Performance Tuning

### For Small Captures (< 10MB):
```bash
# Use simple version - less overhead
java -cp bin com.dpi.SimpleDPIMain small.pcap output.pcap
```

### For Large Captures (> 100MB):
```bash
# Use multi-threaded with more threads
java -Xmx2g -cp bin com.dpi.MultiThreadedDPIMain large.pcap output.pcap \
    --lbs 8 --fps 8
```

### Memory Settings:
```bash
# Set JVM heap size
java -Xmx4g -cp bin com.dpi.MultiThreadedDPIMain input.pcap output.pcap
```

## Requirements

- **Java 11+** (uses var, records coming in v17, but not required)
- **Maven 3.6+** (for building)
- No external dependencies!

## Java Implementation Notes

| Aspect | Java |
|--------|------|
| PCAP Reading | `RandomAccessFile` + `ByteBuffer` |
| Threading | `ExecutorService` + `Runnable` |
| Thread-safe Queue | `BlockingQueue<T>` style queue abstraction |
| Map/Hash | `ConcurrentHashMap` |
| Memory Management | Automatic (GC) |
| Byte Parsing | `ByteBuffer` |

## Extending the Project

### Add a New Application Type

1. Add to `AppType.java`:
```java
TWITCH("Twitch"),
```

2. Add detection in `SNIExtractor.sniToAppType()`:
```java
if (lowerSni.contains("twitch")) {
    return AppType.TWITCH;
}
```

### Add Bandwidth Throttling

```java
// In FastPath.java
if (shouldThrottle(flow)) {
    Thread.sleep(10);  // Delay packet
}
```

### Add Persistent Rule Storage

```java
// Save rules to file
ruleManager.saveToFile("rules.json");

// Load on startup
ruleManager.loadFromFile("rules.json");
```

## Testing

To test with sample traffic, you can use Wireshark to capture real traffic:

```bash
# Capture traffic (on Linux/Mac)
sudo tcpdump -i eth0 -w capture.pcap

# Process it
java -cp bin com.dpi.SimpleDPIMain capture.pcap output.pcap

# Verify output
tcpdump -r output.pcap | head -20
```

## Troubleshooting

### OutOfMemoryError
Increase heap size:
```bash
java -Xmx4g -cp bin com.dpi.MultiThreadedDPIMain input.pcap output.pcap
```

### Slow Processing
For multi-threaded version, try more threads:
```bash
java -cp bin com.dpi.MultiThreadedDPIMain input.pcap output.pcap --lbs 8 --fps 8
```

### No Packets Processed
Verify PCAP file format:
```bash
# Check with tcpdump
tcpdump -r input.pcap | head -5
```

## References

- PCAP Format: [tcpdump.org](https://www.tcpdump.org/)
- TLS Specs: [RFC 5246](https://tools.ietf.org/html/rfc5246)
- TCP/IP Stack: [RFC 791, 793](https://tools.ietf.org/)
- SNI Extension: [RFC 6066](https://tools.ietf.org/html/rfc6066)

---

**Happy DPI'ing!** 🚀
