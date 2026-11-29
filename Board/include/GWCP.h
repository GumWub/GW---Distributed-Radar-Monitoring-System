#pragma once

#include <stdint.h>

//This class abstracts the communication process between 2 layers (stateless)
//hook it up to your send and receive functions and the communication protocol is handled by this class

//Byte by Byte Communication system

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
    InitData = 0,
    ScanResult = 1,
    ScanSettings = 2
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

//Easier to understand the underlying logic
using packet = uint8_t;

class GWCP_CLASS{

private :

    void (*Send)(packet pack);
    packet (*Receive)();


    //Helpers
    uint8_t CraftPacket_D(packet* target, uint8_t number, uint8_t payload);
    uint8_t CraftPacket_S(packet* target, GWCP::StatusPacketType type, uint8_t number, GWCP::DataStructType strtype);

    //Read
    packet ReadInitPacket();
    packet ReadStatusPacket();
    packet ReadDataPacket();
    

    //Send
    void SendInitPacket(DataStructType type);
    void SendStatusPacket();
    void SendDataPacket();

    
public :

    void ReceiveData(DataStructType type, void* structure);
    void SendData(DataStructType type, void* structure);
};

}