#pragma once

#include <stdint.h>

//This class abstracts the communication process between 2 layers (stateless)
//hook it up to your send and receive functions and the communication protocol is handled by this class

//Byte by Byte Communication system


//TODO: Get Rid of the niggerlicious complexity

namespace GWCP{

//Data Packet Structs:
struct ScanSettings
{
    uint8_t SweepMode;
    uint8_t RadarCoverage;
    uint8_t RadarSafetyTimeout;
};

struct InitData
{
    uint8_t RadarMinDist;
    uint8_t RadarMaxDistL;//LowBytes
    uint8_t RadarMaxDistH;//HighBytes
};

struct ScanResult
{
    uint8_t angle;
    uint8_t distance;
    uint8_t flags;
};


//These Are used by the INIT packet
enum class DataStructType : uint8_t
{
    NULL = 0,
    InitData = 1,
    ScanResult = 2,
    ScanSettings = 3,
    Max = ScanSettings
};

//Used in the payload of the Status/Control Packet
enum class StatusPacketType : uint8_t
{
    Init = 0,
    RR = 1,//Received and ready
    SREJ = 2, //Selective reject
    WFC = 3 //Waiting for confirmation (if the transmitter doesn't reiceive a feedback (RR/SREJ) from the receiver, it sends this packet)
};


enum class ID : uint8_t
{
    StatusPacket = 0,
    DataPacket = 1
};

//Helps determine Wether we should treat an INIT packet or not
enum class State : uint8_t
{
    busy,
    free
};

//Easier to understand the underlying logic
using packet_t = uint8_t;
using payload_t = uint8_t;

using status = bool;
constexpr bool success = false;
constexpr bool failure = true;

struct Packet_D
{
    uint8_t number;
    payload_t payload;
};

struct Packet_S
{
    StatusPacketType type;
    uint8_t number;
    DataStructType strtype;
};

union PacketHolder
{
    Packet_D data;
    Packet_S status;
};

struct Packet
{
    ID id;
    PacketHolder packet;
};



class GWCP_CLASS{

private :

    void (*Send)(packet_t pack);
    packet_t (*Receive)();

    State m_state;//refuse any init packet if busy
    uint8_t m_priority;// if we sent an init packet and we received an init packet instead of a reply to our init, behave according to our priority

    //Helpers
    bool IsDataPacket(const Packet& packet) const;
    bool IsDataPacket(const packet_t& packet) const;
    bool IsValidPacket(const Packet& packet) const;


    //======================Custom Codec==========================
    status EncodePacket(packet_t* target, const Packet& packet);
    status DecodePacket(Packet* target, const packet_t& packet);
    //============================================================

    //================Logical Packet Crafting Unit================
    status CraftPacket(Packet* target, const uint8_t& number, const payload_t& payload);
    status CraftPacket(Packet* target, const StatusPacketType& type, const DataStructType& strtype, const uint8_t& number);
    //============================================================
    
    //Receive
    status ReceivePacket(Packet* target);

    //Send
    status SendPacket(const DataStructType& strtype, StatusPacketType type, uint8_t numbers);
    status SendPacket(const uint8_t& number, const uint8_t& payload);

    
public :

    //constructor:
    GWCP_CLASS(void (*send)(packet_t pack), packet_t (*receive)(), uint8_t priority);

    void ReceiveData(DataStructType type, void* structure);
    void SendData(DataStructType type, void* structure);
};

}