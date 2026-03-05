# DPI Engine Java - Complete Architecture Guide

This document provides a complete technical deep dive into the Java implementation of the DPI Engine, explaining how packets flow through the system and how each component works.

## Table of Contents

1. [Project Overview](#1-project-overview)
2. [Architecture Diagram](#2-architecture-diagram)
3. [Data Model](#3-data-model)
4. [Simple Version Walkthrough](#4-simple-version-walkthrough)
5. [Multi-threaded Version Walkthrough](#5-multi-threaded-version-walkthrough)
6. [Component Details](#6-component-details)
7. [Thread Safety](#7-thread-safety)
8. [Performance Considerations](#8-performance-considerations)

---

## 1. Project Overview

The DPI Engine Java is a faithful port of the C++ implementation with idiomatic Java patterns:

- **Simple Version**: Single-threaded, easier to understand
- **Multi-threaded Version**: High-performance with pipeline architecture
- **No External Dependencies**: Only uses Java standard library
- **PCAP Support**: Reads/writes Wireshark capture files
- **SNI Extraction**: TLS handshake analysis
- **Flow-based Blocking**: Creates connections-level rules

---

## 2. Architecture Diagram

### Simple Version

```
┌──────────────────────────────────────────────────────────┐
│                     SimpleDPIMain                        │
│                   (Main Entry Point)                     │
└──────────────┬───────────────────────────────────────────┘
               │
               ▼
┌──────────────────────────────────────────────────────────┐
│                 SimpleDPIEngine                          │
│  ┌─────────────┐  ┌──────────────┐  ┌────────────────┐  │
│  │ RuleManager │  │ConnectionTracker│ │ SNI Extractor│  │
│  └─────────────┘  └──────────────┘  └────────────────┘  │
└──────────────┬───────────────────────────────────────────┘
               │
               ▼
        Main Loop (Sequential)
         │
         ├──►  PcapReader.readNextPacket()
         │          │
         │          ▼
         │     PacketParser.parsePacket()
         │          │
         │          ▼
         │     Extract 5-Tuple
         │          │
         │          ▼
         │     ConnectionTracker.getOrCreateFlow()
         │          │
         │          ▼
         │     SNIExtractor.extract() [if HTTPS]
         │          │
         │          ▼
         │     RuleManager.isBlocked()?
         │          │
         │    ┌─────┴─────┐
         │    ▼           ▼
         │   DROP      FORWARD
         │             │
         └─────────────┼──────────┐
                       ▼          ▼
                 PcapWriter   Stats
```

### Multi-threaded Version

```
                    ┌─────────────────────────────┐
                    │   SimpleDPIMain/            │
                    │   MultiThreadedDPIMain      │
                    └────────────┬────────────────┘
                                 │
                    ┌────────────▼────────────┐
                    │ MultiThreadedDPIEngine  │
                    │ - num LBs: 2-8          │
                    │ - num FPs: 2-8          │
                    └────────────┬────────────┘
                                 │
                      ┌──────────┴──────────┐
                      │                     │
              ┌───────▼──────┐     ┌───────▼──────┐
              │ Reader Thread│     │ Setup Threads│
              │ (reads PCAP) │     │              │
              └───────┬──────┘     └──────────────┘
                      │
                    packet
                      │
         ┌────────────┴────────────┐
         hashFunction(5tuple) % LBcount
         │                         │
         ▼                         ▼
    ┌─────────┐             ┌─────────┐
    │ LB0     │             │ LB1     │ ... (N LBs)
    │Thread   │             │Thread   │
    └──┬──────┘             └──┬──────┘
       │                       │
      packet                 packet
       │                       │
    hashFunction(5tuple) % FPcount
       │                       │
   ┌───┴───┐             ┌───┴───┐
   ▼       ▼             ▼       ▼
  ┌──┐   ┌──┐           ┌──┐   ┌──┐
  │FP│   │FP│           │FP│   │FP│ ... (LBcount × FPcount FPs)
  │  │   │  │           │  │   │  │
  │∩ │ ╱ │∩ │         ╱ │∩ │ ╱ │∩ │
  └──┴───┴──┘         ╱  └──┴───┴──┘
     │                 ╱
     •••────────────••••
     │              │
     └──────┬───────┘
            │
       output → FORWARD packets
            │
         ┌──▼────────────┐
         │Output Queue   │
         │BlockingQueue  │
         └──┬────────────┘
            │
            ▼
      ┌──────────────────┐
      │Output Thread     │
      │WritePackets Loop │
      └──┬───────────────┘
         │
         ▼
      PcapWriter
         │
         ▼
    output.pcap
```

---

## 3. Data Model

### FiveTuple

```java
public class FiveTuple {
    private final long srcIp;      // 32-bit IPv4 as long
    private final long dstIp;      // 32-bit IPv4 as long
    private final int srcPort;     // 16-bit port
    private final int dstPort;     // 16-bit port
    private final int protocol;    // 6=TCP, 17=UDP
}
```

**Key Point**: Immutable and hashable, used as map key in `ConnectionTracker`.

### Flow

```java
public class Flow {
    private final FiveTuple tuple;
    private String sni;            // Domain extracted from TLS handshake
    private AppType appType;       // Classified application
    private boolean blocked;       // Block decision cached
    private long packetCount;      // For statistics
    private long byteCount;
}
```

**State Transitions**:
```
Initial → SNI discovered → App classified → Block decision → All packets blocked
```

### Packet

```java
public class Packet {
    private final FiveTuple tuple;
    private final byte[] data;     // Full packet bytes
    private final long timestamp;
    private byte[] payload;        // SNI or other extracted data
}
```

### AppType

```java
public enum AppType {
    UNKNOWN, HTTP, HTTPS, DNS,
    GOOGLE, YOUTUBE, FACEBOOK, TWITTER, INSTAGRAM, TIKTOK,
    GITHUB, TWITCH, NETFLIX, AWS
}
```

---

## 4. Simple Version Walkthrough

### Packet Journey Through SimpleDPIEngine

#### Step 1: Main Entry Point

```java
SimpleDPIMain.main(args)
  ├─ Create SimpleDPIEngine
  ├─ Parse command-line rules
  │  └─ ruleManager.blockApp(YOUTUBE)
  │  └─ ruleManager.blockIP("192.168.1.50")
  │  └─ ruleManager.blockDomain("facebook")
  └─ engine.process(inputFile, outputFile)
```

#### Step 2: File Opening

```java
engine.process() {
    PcapReader reader = new PcapReader();
    reader.open("input.pcap");
    // ├─ Open file with RandomAccessFile
    // ├─ Read 24-byte global header
    // ├─ Validate magic number (0xa1b2c3d4)
    // └─ Set isValid = true
    
    PcapWriter writer = new PcapWriter();
    writer.open("output.pcap");
    // ├─ Create new output file
    // └─ Write PCAP global header
}
```

#### Step 3: Main Processing Loop

```java
RawPacket raw;
while ((raw = reader.readNextPacket()) != null) {
    // Process one packet
}
```

**What readNextPacket() does:**

```
Read 16-byte PCAP packet header:
├─ timestamp_sec (4 bytes)
├─ timestamp_usec (4 bytes)
├─ incl_len (4 bytes) - how many bytes to read
└─ orig_len (4 bytes) - original packet size

Read incl_len bytes of actual packet data

Return RawPacket object with timestamp and data
```

#### Step 4: Protocol Parsing

```java
PacketParser parser = new PacketParser();
ParsedPacket parsed = parser.parsePacket(raw);
```

**Parser extracts headers layer-by-layer:**

```
Raw packet bytes:
┌─────┬──────────┬─────────┬─────────┬──────────┐
│ 0-13│   14-33  │ 34-53   │ 54-73   │  74+     │
├─────┼──────────┼─────────┼─────────┼──────────┤
│ ETH │    IP    │   TCP   │  TLS    │ Payload  │
│HDR  │   HDR    │  HDR    │  DATA   │          │
└─────┴──────────┴─────────┴─────────┴──────────┘

Parsing steps:

1. parseEthernet(data, ParsedPacket)
   ├─ Read bytes 0-5 → srcMac: "aa:bb:cc:dd:ee:ff"
   ├─ Read bytes 6-11 → dstMac: "00:11:22:33:44:55"
   ├─ Read bytes 12-13 → etherType
   └─ Check etherType == 0x0800 (IPv4) → return true

2. parseIPv4(data, ParsedPacket)
   ├─ Read byte 0[4-7] → version == 4? 
   ├─ Read byte 0[0-3] → headerLen (in 32-bit words)
   ├─ Read byte 9 → protocol (6=TCP, 17=UDP)
   ├─ Read bytes 12-15 → srcIp: "192.168.1.100"
   ├─ Read bytes 16-19 → dstIp: "172.217.14.206"
   └─ Continue to TCP/UDP parsing

3. parseTCP(data, ParsedPacket)
   ├─ Read bytes at IP_OFFSET+0-1 → srcPort (network byte order)
   ├─ Read bytes at IP_OFFSET+2-3 → dstPort
   ├─ Read byte at IP_OFFSET+12[4-7] → TCP data offset
   ├─ Calculate payload start = IP_OFFSET + TCP_DATA_OFFSET
   ├─ Calculate payload length = total length - payload start
   └─ Extract payload to ParsedPacket.payload
```

**Important: Network Byte Order**

Network protocols use big-endian:
```java
int port = readUint16BE(data, offset);
// = ((data[offset] & 0xFF) << 8) | (data[offset + 1] & 0xFF)

// Example: bytes [0x01, 0xBB] = port 443
// (0x01 << 8) | 0xBB = 0x01BB = 443
```

#### Step 5: Extract 5-Tuple (Flow Identification)

```java
FiveTuple tuple = new FiveTuple(
    FiveTuple.ipToLong(parsed.srcIp),           // "192.168.1.100" → 0xC0A80164
    FiveTuple.ipToLong(parsed.dstIp),           // "172.217.14.206" → 0xACD90ECE
    parsed.srcPort,                              // 54321
    parsed.dstPort,                              // 443
    parsed.protocol                              // 6 (TCP)
);
```

#### Step 6: Flow Management

```java
Flow flow = tracker.getOrCreateFlow(tuple);

// In ConnectionTracker.getOrCreateFlow():
return flows.computeIfAbsent(tuple, k -> new Flow(tuple));
// If flow exists → return it
// If not exists → create new with AppType.UNKNOWN
```

#### Step 7: SNI Extraction (Deep Inspection)

```java
if (parsed.dstPort == 443 && parsed.payload.length > 5) {
    Optional<String> sni = SNIExtractor.extract(
        parsed.payload, 
        parsed.payload.length
    );
    
    if (sni.isPresent()) {
        flow.setSni(sni.get());               // "www.youtube.com"
        flow.setAppType(
            SNIExtractor.sniToAppType(sni.get())  // AppType.YOUTUBE
        );
    }
}
```

**SNI Extraction Algorithm:**

```
1. Check TLS record header:
   if (payload[0] != 0x16) return empty;      // Not handshake
   if (payload[5] != 0x01) return empty;      // Not Client Hello

2. Skip session ID length and data:
   offset = 43
   sessionLen = payload[43]
   offset += 1 + sessionLen

3. Skip cipher suites:
   cipherLen = readUint16BE(payload, offset)
   offset += 2 + cipherLen

4. Skip compression methods:
   compLen = payload[offset]
   offset += 1 + compLen

5. Read and scan extensions:
   extensionsLen = readUint16BE(payload, offset)
   offset += 2
   
   while (offset < extensionsLen) {
       extType = readUint16BE(payload, offset)
       extLen = readUint16BE(payload, offset + 2)
       
       if (extType == 0x0000) {  // SNI!
           // Parse SNI value
           sniLen = readUint16BE(payload, offset + 3)
           return String from (offset + 5) to (offset + 5 + sniLen)
       }
       
       offset += 4 + extLen
   }
```

#### Step 8: Rule Checking

```java
if (ruleManager.isBlocked(tuple.getSrcIp(), flow.getAppType(), flow.getSni())) {
    flow.setBlocked(true);
    tracker.recordDropped();
} else {
    tracker.recordForwarded();
    writer.writePacket(raw.getData(), raw.getTimestamp());
}
```

**Rule Checking Logic:**

```java
boolean isBlocked(long srcIp, AppType appType, String sni) {
    // Check IP blacklist
    if (blockedIps.contains(srcIp)) {
        return true;
    }
    
    // Check app blacklist
    if (blockedApps.contains(appType)) {
        return true;
    }
    
    // Check domain blacklist (substring match)
    if (sni != null) {
        String lowerSni = sni.toLowerCase();
        for (String domain : blockedDomains) {
            if (lowerSni.contains(domain)) {
                return true;
            }
        }
    }
    
    return false;
}
```

#### Step 9: Output

```java
// If not blocked:
writer.writePacket(raw.getData(), raw.getTimestamp());

// What writePacket() does:
// 1. Convert timestamp to seconds and microseconds
// 2. Write PCAP packet header (16 bytes):
//    - timestamp_sec (4 bytes)
//    - timestamp_usec (4 bytes)
//    - incl_len (4 bytes) = packet data length
//    - orig_len (4 bytes) = original packet size
// 3. Write packet data
// 4. Flush to file
```

#### Step 10: Statistics

```java
// After all packets processed:
engine.printStatistics();
// ├─ Print total packets, bytes, TCP/UDP counts
// ├─ Print forwarded vs dropped
// ├─ Application breakdown (with ASCII graphs)
// └─ Detected SNIs (domains)
```

---

## 5. Multi-threaded Version Walkthrough

### Packet Journey Through MultiThreadedDPIEngine

#### Architecture Overview

```
Input PCAP → Reader Thread
            ├─ LB0 Queue ─► LB0 Thread ┐
            │                           ├─ FP0-FP3 Queues
            └─ LB1 Queue ─► LB1 Thread ┘
                                        
                           Each FP:
                           
                ┌─► FP0 Thread ─┐
                │                ├─► Output Queue ─► Output Writer
                ├─► FP1 Thread ─┤
                │                │
                └─► FP2 Thread ─┤
                                │
                ┌─► FP3 Thread ─┘
```

#### Key Difference from Simple Version

**Simple Version:** All processing sequential
```
Pkt1 → Parse → SNI → Check → Write
Pkt2 → Parse → SNI → Check → Write
Pkt3 → Parse → SNI → Check → Write
```

**Multi-threaded:** Pipelined processing
```
Reader  │ Pkt1 Pkt2 Pkt3 Pkt4 ... → LB queues
        │
LB0     │          │ Pkt1 Pkt3 ... → FP queues
LB1     │          │ Pkt2 Pkt4 ...
        │
FP0-3   │                    │ Parse/SNI/Check/Write in parallel
```

#### Thread Initialization

```java
MultiThreadedDPIEngine engine = new MultiThreadedDPIEngine(
    numLBs = 2,        // 2 Load Balancer threads
    numFPsPerLB = 2    // 2 Fast Path threads per LB
);

// Creates:
// - 4 FastPath objects (2 × 2)
// - 2 LoadBalancer objects
// Each with its own ThreadSafeQueue

ExecutorService executor = Executors.newFixedThreadPool(5);
// Size = 1 reader + 2 LBs + 4 FPs + 1 output = 8 threads
```

#### Thread 1: Reader Thread (Main Thread)

```java
public void process(String inputFile, String outputFile) {
    running.set(true);
    
    // Start all worker threads
    for (LoadBalancer lb : loadBalancers) {
        executor.submit(lb::run);  // Start LB thread
    }
    
    for (FastPath fp : fastPaths) {
        executor.submit(fp::run);  // Start FP thread
    }
    
    executor.submit(() -> outputWriterThread());  // Start writer
    
    // Main loop: read and distribute packets
    while ((raw = reader.readNextPacket()) != null) {
        ParsedPacket parsed = PacketParser.parsePacket(raw);
        
        FiveTuple tuple = new FiveTuple(...);
        
        // Extract SNI early (in reader thread)
        String sni = null;
        if (parsed.dstPort == 443 && parsed.payload.length > 5) {
            var sniOpt = SNIExtractor.extract(parsed.payload, ...);
            if (sniOpt.isPresent()) {
                sni = sniOpt.get();
            }
        }
        
        Packet pkt = new Packet(tuple, raw.getData(), timestamp);
        if (sni != null) {
            pkt.setPayload(sni.getBytes());  // Attach SNI to packet
        }
        
        // Distribute to Load Balancer using consistent hashing
        int lbIdx = hash(tuple) % numLBs;
        loadBalancers.get(lbIdx).queuePacket(pkt);
        // Packet goes to LB's input queue
    }
    
    reader.close();
    System.out.println("Done reading packets");
    
    // Stop load balancers
    Thread.sleep(1000);  // Let them finish
    loadBalancers.forEach(LoadBalancer::stop);
    
    // Stop fast paths
    Thread.sleep(1000);
    fastPaths.forEach(FastPath::stop);
    
    // Wait for writer to finish
    running.set(false);
    Thread.sleep(500);
    
    executor.shutdown();
}
```

#### Thread 2+3: Load Balancer Threads

```java
public void run() {
    while (running) {
        Packet pkt = inputQueue.poll();  // BlockingQueue.poll()
        if (pkt != null) {
            // Consistent hashing to select Fast Path
            // Same packet always goes to same FP!
            int fpIdx = hash(pkt.getTuple()) % fastPaths.size();
            fastPaths.get(fpIdx).queuePacket(pkt);
            // Packet goes to FP's input queue
            dispatchedCount.incrementAndGet();
        } else {
            Thread.sleep(1);  // Wait a bit if queue empty
        }
    }
}
```

**Why Consistent Hashing?**

```
Connection to YouTube:

Packet 1 (SYN):           hash → FP 2
Packet 2 (SYN-ACK):       hash → FP 2  ← Same FP!
Packet 3 (ACK):           hash → FP 2  ← Maintains order
Packet 4 (Client Hello):  hash → FP 2  ← SNI extracted here
Packet 5 (Data):          hash → FP 2  ← Can reference FP2's flow

If packets went to different FPs, each would have separate Flow object!
```

#### Thread 4-7: Fast Path Threads

```java
public void run() {
    while (running) {
        Packet pkt = inputQueue.poll();
        if (pkt != null) {
            processPacket(pkt);
            processedCount.incrementAndGet();
        } else {
            Thread.sleep(1);
        }
    }
}

private void processPacket(Packet pkt) {
    FiveTuple tuple = pkt.getTuple();
    
    // Get or create flow from global tracker
    Flow flow = tracker.getOrCreateFlow(tuple);
    
    // Record packet in statistics
    tracker.recordPacket(tuple, pkt.getLength(), tuple.getProtocol());
    
    // Classify flow if SNI attached
    if (flow.getSni() == null && pkt.getPayload().length > 0) {
        String sniStr = new String(pkt.getPayload());
        flow.setSni(sniStr);
        flow.setAppType(SNIExtractor.sniToAppType(sniStr));
        sniStats.merge(sniStr, 1, Integer::sum);
    }
    
    // Check blocking rules
    if (ruleManager.isBlocked(tuple.getSrcIp(), flow.getAppType(), flow.getSni())) {
        flow.setBlocked(true);
        tracker.recordDropped();
    } else {
        tracker.recordForwarded();
        outputQueue.push(pkt);  // Send to output writer
    }
}
```

#### Thread 8: Output Writer Thread

```java
private void outputWriterThread(PcapWriter writer) {
    while (running.get() || !outputQueue.isEmpty()) {
        Packet pkt = outputQueue.poll();
        if (pkt != null) {
            writer.writePacket(pkt.getData(), pkt.getTimestamp());
        } else if (running.get()) {
            Thread.sleep(10);  // Wait if queue empty but still running
        }
    }
}
```

#### Thread Safety Mechanisms

```java
// 1. BlockingQueue for thread-safe communication
ThreadSafeQueue<Packet> queue = new ThreadSafeQueue<>();

// Internally uses:
private final BlockingQueue<T> queue;

queue.push(pkt);  // Thread A
// calls queue.put(pkt)
// - Acquires lock
// - Adds to queue
// - Releases lock
// - Signals waiting consumers

pkt = queue.pop();  // Thread B
// calls queue.take()
// - Acquires lock
// - If empty, waits
// - If item available, removes and returns
// - Releases lock

// 2. ConcurrentHashMap for thread-safe flow tracking
Map<FiveTuple, Flow> flows = new ConcurrentHashMap<>();
// ├─ Atomic put operations
// ├─ Atomic read operations
// └─ No locks on reads (segment-based locking)

// 3. Atomic counters for statistics
AtomicLong totalPackets = new AtomicLong(0);
totalPackets.incrementAndGet();  // Thread-safe increment

// 4. Volatile for stop flags
volatile boolean running = true;
running = false;  // Visible to all threads immediately
```

---

## 6. Component Details

### PcapReader.java

```java
public class PcapReader {
    private RandomAccessFile file;
    private boolean isValid;
    
    public boolean open(String filename) {
        file = new RandomAccessFile(filename, "r");
        
        byte[] headerBytes = new byte[24];
        file.read(headerBytes);
        
        ByteBuffer bb = ByteBuffer.wrap(headerBytes).order(ByteOrder.LITTLE_ENDIAN);
        int magic = bb.getInt();
        
        if (magic != PCAP_MAGIC) {
            return false;
        }
        
        isValid = true;
        return true;
    }
    
    public RawPacket readNextPacket() throws IOException {
        byte[] headerBytes = new byte[16];
        int read = file.read(headerBytes);
        if (read != 16) return null;
        
        ByteBuffer bb = ByteBuffer.wrap(headerBytes).order(ByteOrder.LITTLE_ENDIAN);
        int tsSec = bb.getInt();
        int tsUsec = bb.getInt();
        int inclLen = bb.getInt();
        int origLen = bb.getInt();
        
        long timestamp = tsSec * 1000L + tsUsec / 1000L;
        
        byte[] packetData = new byte[inclLen];
        read = file.read(packetData);
        if (read != inclLen) return null;
        
        return new RawPacket(timestamp, packetData, inclLen);
    }
}
```

**Key Points:**
- Uses RandomAccessFile for binary I/O
- Little-endian byte order for network (most systems)
- Reads PCAP headers and packet data sequentially

### PacketParser.java

```java
public static FiveTuple parse(RawPacket raw) {
    ParsedPacket parsed = new ParsedPacket(raw.getData(), raw.getLength());
    parsePacket(parsed);
    
    if (parsed.srcIp != null && parsed.dstIp != null) {
        return new FiveTuple(
            FiveTuple.ipToLong(parsed.srcIp),
            FiveTuple.ipToLong(parsed.dstIp),
            parsed.srcPort,
            parsed.dstPort,
            parsed.protocol
        );
    }
    return null;
}

private static boolean parseEthernet(byte[] data, int length, ParsedPacket parsed) {
    if (length < 14) return false;
    
    parsed.dstMac = formatMac(data, 0);
    parsed.srcMac = formatMac(data, 6);
    
    int etherType = ((data[12] & 0xFF) << 8) | (data[13] & 0xFF);
    return etherType == 0x0800;  // IPv4
}

private static boolean parseIPv4(byte[] data, int length, ParsedPacket parsed) {
    if (length < 34) return false;
    
    int ipOffset = 14;
    byte version = (byte) ((data[ipOffset] >> 4) & 0x0F);
    if (version != 4) return false;
    
    int headerLen = (data[ipOffset] & 0x0F) * 4;
    parsed.protocol = data[ipOffset + 9] & 0xFF;
    
    parsed.srcIp = formatIPv4(data, ipOffset + 12);
    parsed.dstIp = formatIPv4(data, ipOffset + 16);
    
    // Continue with TCP/UDP parsing...
}
```

**Bit Extraction from IP header:**
```
Byte 0:   [Version: 4 bits][Header Length: 4 bits]
          
version = (byte0 >> 4) & 0x0F     // Shift right 4, mask lower 4
headerLen = byte0 & 0x0F          // Mask lower 4 bits
```

### SNIExtractor.java

```java
public static Optional<String> extract(byte[] payload, int length) {
    if (payload == null || length < 44) {
        return Optional.empty();
    }
    
    // Check TLS record header
    if ((payload[0] & 0xFF) != 0x16) {  // Content type = Handshake
        return Optional.empty();
    }
    
    if ((payload[5] & 0xFF) != 0x01) {  // Handshake type = Client Hello
        return Optional.empty();
    }
    
    return extractSNIFromClientHello(payload, length);
}

private static Optional<String> extractSNIFromClientHello(byte[] data, int length) {
    int offset = 43;
    
    // Skip Session ID
    int sessionLen = data[offset] & 0xFF;
    offset += 1 + sessionLen;
    
    // Skip Cipher Suites
    int cipherLen = readUint16BE(data, offset);
    offset += 2 + cipherLen;
    
    // Skip Compression Methods
    int compLen = data[offset] & 0xFF;
    offset += 1 + compLen;
    
    // Read Extensions Length
    int extLen = readUint16BE(data, offset);
    offset += 2;
    
    // Search for SNI extension (type 0x0000)
    int extEnd = offset + extLen;
    while (offset + 4 <= extEnd && offset < length) {
        int extType = readUint16BE(data, offset);
        int extDataLen = readUint16BE(data, offset + 2);
        
        if (extType == 0x0000) {  // SNI!
            int sniLen = readUint16BE(data, offset + 3);
            String sni = new String(data, offset + 5, sniLen);
            return Optional.of(sni);
        }
        
        offset += 4 + extDataLen;
    }
    
    return Optional.empty();
}
```

### RuleManager.java

```java
public class RuleManager {
    private final Set<Long> blockedIps;
    private final Set<AppType> blockedApps;
    private final Set<String> blockedDomains;
    
    public void blockIP(String ipStr) {
        long ip = FiveTuple.ipToLong(ipStr);
        blockedIps.add(ip);
    }
    
    public boolean isBlocked(long srcIp, AppType appType, String sni) {
        if (blockedIps.contains(srcIp)) return true;
        if (blockedApps.contains(appType)) return true;
        
        if (sni != null) {
            String lowerSni = sni.toLowerCase();
            for (String domain : blockedDomains) {
                if (lowerSni.contains(domain)) {
                    return true;
                }
            }
        }
        
        return false;
    }
}
```

**Rule Priority:**
1. IP-based (fastest check)
2. App-based (precomputed classification)
3. Domain-based (string substring match, slowest)

---

## 7. Thread Safety

### BlockingQueue Implementation

```java
public class ThreadSafeQueue<T> {
    private final BlockingQueue<T> queue = new LinkedBlockingQueue<>();
    
    public void push(T item) throws InterruptedException {
        queue.put(item);  // Blocks if queue full
    }
    
    public T pop() throws InterruptedException {
        return queue.take();  // Blocks if queue empty
    }
}
```

**How it works:**
```
Thread A (Producer)           Thread B (Consumer)
queue.put(item)  ────────┐
  [acquires lock] writes     │
                             │     queue.take()
                             ├──────►[waits for lock]
                             │     [lock acquired]
[releases lock]             │     [reads]
                             │     [releases lock]
[signals consumer] ◄─────────┤
                             [wakes up]
```

### Race Condition Examples

**Without synchronization (WRONG):**
```java
// Thread A
if (!flow.isBlocked()) {  // Read 1
    outputQueue.push(pkt);
}

// Thread B (concurrent)
flow.setBlocked(true);    // Write

// Result: Blocked packet written to output!
```

**With Java solution:**
```java
// Flow is protected by ConcurrentHashMap
Flow flow = flows.computeIfAbsent(tuple, k -> new Flow(tuple));
// ├─ Atomic read or create
// ├─ Only one thread modifies a flow
// └─ Safe from race conditions

// BlockingQueue is thread-safe
outputQueue.push(pkt);  // Synchronized internally
```

---

## 8. Performance Considerations

### Memory Usage

**Simple Version:**
```
Per packet:
  - RawPacket: 8 bytes (overhead) + packet size + payload
  - ParsedPacket: ~200 bytes
  - Flow object: ~300 bytes (created once per connection)

Total for 1,000,000 packets:
  ≈ 1GB (packets) + 50MB (metadata)
```

**Multi-threaded Version:**
```
Additional overhead:
  - LB thread queues: 5,000 packets × 200 bytes = 1MB each
  - FP thread queues: 5,000 packets × 200 bytes = 1MB each
  - Thread structures: ≈10MB total

Total: Previous + ~20MB queue overhead
```

### Tuning Parameters

**Small Captures (< 50MB):**
```bash
java SimpleDPIMain input.pcap output.pcap
# Use simple version - less overhead
```

**Medium Captures (50-500MB):**
```bash
java MultiThreadedDPIMain input.pcap output.pcap --lbs 2 --fps 2
# 4 total threads
```

**Large Captures (> 500MB):**
```bash
java -Xmx4g MultiThreadedDPIMain input.pcap output.pcap --lbs 8 --fps 8
# 64 total threads, 4GB heap
```

### Throughput Estimation

**Simple Version:**
- Parsing: ~50,000 pkt/sec
- SNI extraction: ~20,000 pkt/sec (only HTTPS)
- Overall: ~30,000 pkt/sec

**Multi-threaded Version:**
- Per FP thread: ~30,000 pkt/sec
- With N threads: ~30,000 × N pkt/sec (ideally)
- Practical: ~20,000 × N (due to I/O contention)

### Bottlenecks

1. **I/O** - Reading input and writing output
2. **Hashing** - Consistent hashing on every packet
3. **String operations** - SNI extraction and domain matching
4. **GC** - Java garbage collection with large heaps

---

## Conclusion

The Java DPI Engine successfully translates the C++ design while leveraging Java's strengths:
- **Thread safety** via BlockingQueue and ConcurrentMap
- **Simpler I/O** with ByteBuffer
- **Better resource management** with GC (though pay attention to tuning)
- **Identical packet flow** logic as C++ version

The choice between simple and multi-threaded versions depends on your input size and available CPU cores.

