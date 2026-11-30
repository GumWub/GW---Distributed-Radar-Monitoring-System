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
using packet = uint8_t;

struct Packet_D
{
    uint8_t number;
    uint8_t payload;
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

    void (*Send)(packet pack);
    packet (*Receive)();


    InitData m_init_data;
    ScanSettings m_settings;
    ScanResult m_result;

    void* m_struct_arr[3];


    //Helpers
    uint8_t EncodePacket(packet* target, const Packet& packet);
    uint8_t DecodePacket(Packet* target, const packet& packet);
    bool IsDataPacket(GWCP::packet packet);

    //Read
    packet ReadStatusPacket();
    packet ReadDataPacket();
    

    //Send
    void SendInitPacket(DataStructType type);
    void SendStatusPacket(StatusPacketType type, uint8_t number);
    void SendDataPacket(uint8_t number, uint8_t payload);

    
public :

    void ReceiveData(DataStructType type, void* structure);
    void SendData(DataStructType type, void* structure);
};

}