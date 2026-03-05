# Project Files Reference

Complete guide to all files in the DPI Engine Java project.

## Documentation Files

### README.md
**Purpose:** Main project documentation
**Contains:**
- Project overview and structure
- Building instructions (Maven and manual)
- Usage examples for both versions
- How it works (brief)
- Key classes reference
- Troubleshooting guide
- Performance tuning
- Testing instructions

**When to read:** First - start here!

### QUICKSTART.md
**Purpose:** Get up and running in 5 minutes
**Contains:**
- Quick build and run instructions
- Common troubleshooting
- Understanding output
- Common use cases
- Performance tips

**When to read:** If you want results fast

### ARCHITECTURE.md
**Purpose:** Deep technical dive into system design
**Contains:**
- Detailed architecture diagrams
- Complete data model explanation
- Packet journey walkthrough (simple version)
- Packet journey walkthrough (multi-threaded)
- Component details with code examples
- Thread safety explanation
- Performance considerations

**When to read:** To understand how it works

### COMPARISON.md
**Purpose:** Java vs C++ implementation details
**Contains:**
- Detailed comparisons of each component
- Code examples side-by-side
- Design pattern differences
- Performance comparison table
- Pros/cons of each language

**When to read:** If you know the C++ version

### BUILD_INSTRUCTIONS.txt
**Purpose:** Step-by-step build guide
**Contains:**
- Maven setup
- Manual compilation steps
- Troubleshooting build issues
- Directory structure after build

---

## Source Code Files (src/main/java/com/dpi/)

### Model Layer (model/)

#### AppType.java
Enumeration of supported applications (YOUTUBE, FACEBOOK, etc.)

#### FiveTuple.java
Network flow identifier: source IP, dest IP, source port, dest port, protocol
- Immutable and hashable
- Used as key in ConnectionTracker.flows

#### Flow.java
Connection state tracker
- SNI extracted from TLS handshake
- Application type classification
- Blocked/forwarded decision
- Statistics (packet count, bytes)

#### RawPacket.java
Raw packet from PCAP file
- Timestamp and data
- No parsing, just raw bytes

#### ParsedPacket.java
Parsed protocol headers
- MAC addresses
- IP addresses and ports
- Protocol type
- Extracted payload

#### Packet.java
Processed packet ready for engine
- 5-tuple
- Full packet data
- Timestamp
- Attached payload (SNI, etc.)

---

### Parser Layer (parser/)

#### PcapReader.java
PCAP file reading
- Opens PCAP files
- Validates magic number
- Reads packets sequentially
- Returns RawPacket objects

**Key Methods:**
- `open(filename)`: Open PCAP file
- `readNextPacket()`: Get next packet or null

#### PacketParser.java
Network protocol parsing
- Ethernet header extraction (MACs)
- IPv4 header extraction (IPs, protocol)
- TCP/UDP header extraction (ports)
- Helper methods for byte reading (network byte order conversion)

**Key Methods:**
- `parsePacket(RawPacket)`: Returns ParsedPacket
- `parse(RawPacket)`: Returns FiveTuple

---

### Extraction Layer (extraction/)

#### SNIExtractor.java
TLS/HTTP analysis for domain extraction
- Extract SNI from TLS Client Hello
- Extract Host header from HTTP
- Map SNI to AppType
- Contains app detection heuristics

**Key Methods:**
- `extract(payload, length)`: Extract SNI from TLS
- `extractHTTPHost(payload, length)`: Extract Host header
- `sniToAppType(sni)`: Classify application

---

### Core Layer (core/)

#### PcapWriter.java
PCAP file output
- Creates output PCAP files
- Writes global header
- Writes packet headers and data
- Maintains file format compatibility

**Key Methods:**
- `open(filename)`: Create output file
- `writePacket(data, timestamp)`: Write packet
- `close()`: Finalize file

#### RuleManager.java
Blocking rules management
- Block by IP address
- Block by application type
- Block by domain (substring match)
- Check if packet should be blocked

**Key Methods:**
- `blockIP(ip)`: Add IP to blacklist
- `blockApp(app)`: Add app to blacklist
- `blockDomain(domain)`: Add domain to blacklist
- `isBlocked(srcIp, appType, sni)`: Check rules

#### ConnectionTracker.java
Flow state and statistics
- Track flows by 5-tuple
- Maintain global statistics
- Application breakdown
- Get or create flow

**Key Methods:**
- `getOrCreateFlow(tuple)`: Get flow or create new
- `recordPacket(tuple, length, protocol)`: Track packet
- `recordForwarded()`: Increment forwarded counter
- `recordDropped()`: Increment dropped counter
- `getAppStatistics()`: Get app breakdown

#### ThreadSafeQueue.java
Thread-safe packet passing
- Wraps BlockingQueue
- Provides push/pop interface
- Handles InterruptedException
- Used for inter-thread communication

**Key Methods:**
- `push(item)`: Add to queue (blocks if full)
- `pop()`: Remove from queue (blocks if empty)
- `poll()`: Non-blocking remove
- `clear()`: Empty queue

---

### Engine Layer (engine/)

#### SimpleDPIEngine.java
Single-threaded DPI engine
- Main processing loop
- Sequential packet processing
- Statistics collection
- Blocking rule application

**Key Methods:**
- `process(inputFile, outputFile)`: Main entry point
- `addBlockingRule(rule, value)`: Add rules
- `printStatistics()`: Output results

#### MultiThreadedDPIEngine.java
Multi-threaded DPI orchestrator
- Thread pool management
- Load balancer coordination
- Fast path thread management
- Output writer coordination
- Overall statistics

**Key Methods:**
- `process(inputFile, outputFile)`: Main entry point
- `addBlockingRule(rule, value)`: Add rules
- `printStatistics()`: Output results

#### LoadBalancer.java
Load balancer thread
- Receives packets from reader
- Distributes to fast paths using consistent hashing
- Ensures same flow always goes to same FP

**Key Methods:**
- `run()`: Main thread loop
- `queuePacket(pkt)`: Queue for processing
- `stop()`: Shutdown thread

#### FastPath.java
Fast path processor thread
- Receives packets from load balancer
- Performs DPI (SNI extraction)
- Checks blocking rules
- Forwards to output queue

**Key Methods:**
- `run()`: Main thread loop
- `queuePacket(pkt)`: Queue for processing
- `stop()`: Shutdown thread

---

### Main Entry Points (/)

#### SimpleDPIMain.java
Entry point for simple version
- Parse command-line arguments
- Create SimpleDPIEngine
- Apply blocking rules
- Call process()

**Usage:**
```
java com.dpi.SimpleDPIMain input.pcap output.pcap [options]
```

#### MultiThreadedDPIMain.java
Entry point for multi-threaded version
- Parse command-line arguments (including thread counts)
- Create MultiThreadedDPIEngine
- Apply blocking rules
- Call process()

**Usage:**
```
java com.dpi.MultiThreadedDPIMain input.pcap output.pcap [--lbs N] [--fps N] [options]
```

---

## Build Files

### pom.xml
Maven project configuration
- Java 11 target
- No external dependencies
- Build plugins
- Shade plugin for fat JAR

### build.sh
Linux/Mac build script
- Compiles all Java files
- Creates bin/ directory
- Prints usage examples
- Optional: run with arguments

**Usage:**
```bash
chmod +x build.sh
./build.sh
./build.sh com.dpi.SimpleDPIMain input.pcap output.pcap
```

### build.bat
Windows build script
- Compiles all Java files
- Creates bin/ directory
- Prints usage examples
- Optional: run with arguments

**Usage:**
```batch
build.bat
build.bat com.dpi.SimpleDPIMain input.pcap output.pcap
```

---

## Project Structure

```
dpi-engine-java/
├── pom.xml                                    # Maven config
├── build.sh                                   # Linux/Mac build
├── build.bat                                  # Windows build
├── README.md                                  # Main documentation
├── QUICKSTART.md                              # Quick start guide
├── ARCHITECTURE.md                            # Deep dive
├── COMPARISON.md                              # Java vs C++
├── FILES.md                                   # This file
├── target/
│   ├── classes/                               # Compiled Java
│   └── dpi-engine-simple-2.0.jar              # Maven JAR
├── bin/                                       # Manual compilation output
│   └── com/dpi/
└── src/main/java/com/dpi/
    ├── SimpleDPIMain.java
    ├── MultiThreadedDPIMain.java
    ├── model/
    │   ├── AppType.java
    │   ├── FiveTuple.java
    │   ├── Flow.java
    │   ├── RawPacket.java
    │   ├── ParsedPacket.java
    │   └── Packet.java
    ├── parser/
    │   ├── PcapReader.java
    │   └── PacketParser.java
    ├── extraction/
    │   └── SNIExtractor.java
    ├── core/
    │   ├── PcapWriter.java
    │   ├── RuleManager.java
    │   ├── ConnectionTracker.java
    │   └── ThreadSafeQueue.java
    └── engine/
        ├── SimpleDPIEngine.java
        ├── MultiThreadedDPIEngine.java
        ├── LoadBalancer.java
        └── FastPath.java
```

---

## File Statistics

| Category | Count | Purpose |
|----------|-------|---------|
| Model classes | 6 | Data structures |
| Parser classes | 2 | Protocol extraction |
| Extraction classes | 1 | Application classification |
| Core classes | 4 | Engine infrastructure |
| Engine classes | 4 | Main processing |
| Main classes | 2 | Entry points |
| **Total Java files** | **19** | |
| Documentation | 5 | Guides and references |
| Build files | 3 | Compilation/execution |

---

## Recommended Reading Order

1. **Start here:** README.md (overview)
2. **Want quick results:** QUICKSTART.md (5-minute setup)
3. **Understand the code:** ARCHITECTURE.md (detailed walkthrough)
4. **Need specifics:** Look at individual class docs above
5. **Know C++?** COMPARISON.md (side-by-side comparison)

---

## Class Dependency Graph

```
Main Entry Points
├── SimpleDPIMain → SimpleDPIEngine
│   └── Depends on:
│       ├── PcapReader
│       ├── PcapWriter
│       ├── PacketParser
│       ├── SNIExtractor
│       ├── RuleManager
│       └── ConnectionTracker
│
└── MultiThreadedDPIMain → MultiThreadedDPIEngine
    └── Depends on:
        ├── LoadBalancer
        ├── FastPath
        ├── PcapReader
        ├── PcapWriter
        ├── PacketParser (in LoadBalancer/FastPath)
        ├── SNIExtractor (in FastPath)
        ├── RuleManager
        ├── ConnectionTracker
        ├── ThreadSafeQueue
        └── ExecutorService

Common Dependencies:
├── Model classes: AppType, FiveTuple, Flow, RawPacket, ParsedPacket, Packet
└── Core utilities: PcapReader, PcapWriter, PacketParser, SNIExtractor
```

---

## Data Flow Through Classes

### Simple Version

```
SimpleDPIMain
    ↓
SimpleDPIEngine.process()
    ├─ PcapReader.readNextPacket() → RawPacket
    ├─ PacketParser.parsePacket() → ParsedPacket
    ├─ PacketParser.parse() → FiveTuple
    ├─ ConnectionTracker.getOrCreateFlow() → Flow
    ├─ SNIExtractor.extract() → Optional<String>
    ├─ SNIExtractor.sniToAppType() → AppType
    ├─ RuleManager.isBlocked() → boolean
    ├─ PcapWriter.writePacket() [if not blocked]
    └─ ConnectionTracker statistics
```

### Multi-threaded Version

```
MultiThreadedDPIMain
    ↓
MultiThreadedDPIEngine.process()
    ├─ Create LoadBalancer × N
    ├─ Create FastPath × (N × M)
    ├─ Submit to ExecutorService
    │
    ├─ Reader Thread:
    │   ├─ PcapReader.readNextPacket() → RawPacket
    │   ├─ PacketParser.parsePacket() → ParsedPacket
    │   ├─ SNIExtractor.extract() [early]
    │   ├─ Create Packet with SNI
    │   └─ LoadBalancer Queue push
    │
    ├─ LoadBalancer Thread (× N):
    │   ├─ Get Packet from input queue
    │   ├─ Hash to select FastPath
    │   └─ FastPath Queue push
    │
    ├─ FastPath Thread (× N×M):
    │   ├─ Get Packet from input queue
    │   ├─ ConnectionTracker.getOrCreateFlow()
    │   ├─ SNIExtractor.sniToAppType()
    │   ├─ RuleManager.isBlocked()
    │   └─ Output Queue push [if not blocked]
    │
    └─ Output Thread:
        ├─ Get Packet from output queue
        └─ PcapWriter.writePacket()
```

---

## Testing Checklist

- [ ] Simple version with small PCAP (< 1MB)
- [ ] Simple version with large PCAP (> 100MB)
- [ ] Multi-threaded version with default threads
- [ ] Multi-threaded version with --lbs 8 --fps 8
- [ ] Blocking rules (app, IP, domain)
- [ ] Verify output PCAP is valid (tcpdump -r)
- [ ] Check packet counts (forwarded vs dropped)
- [ ] Check app breakdown in statistics

---

## Extension Points

Want to modify the system? These files are key:

1. **Add new app type:**
   - Modify: `AppType.java` (add enum)
   - Modify: `SNIExtractor.sniToAppType()` (add detection)

2. **Add new blocking rule type:**
   - Modify: `RuleManager.java` (add blockXXX method, add collection, update isBlocked)

3. **Change parsing logic:**
   - Modify: `PacketParser.java` (change header extraction)

4. **Add metrics/monitoring:**
   - Modify: `ConnectionTracker.java` (add counters)
   - Modify: PrintStatistics in engines

5. **Change output format:**
   - Modify: `PcapWriter.java` (change byte order, format)

6. **Improve thread pool:**
   - Modify: `MultiThreadedDPIEngine.java` (tune thread counts)
   - Modify: `ThreadSafeQueue.java` (change queue capacity)

