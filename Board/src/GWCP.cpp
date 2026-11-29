#include "GWCP.h"

//I'm not keen on typing GWCP:: everytime
#define packet GWCP::packet

    //Helpers
    uint8_t GWCP::GWCP_CLASS::CraftPacket_D(packet* target ,uint8_t number, uint8_t payload)
    {
        //byte - data packet = |0|00|0 0000 ==> first section is the ID, 2nd one is the number (every struct has a maximum of 3 fields), the 3rd one is the payload

        packet pack = 0;//Create an empty packet
        if(target == nullptr || number > 3 || payload > 31)
            return 1;
        
        pack = (static_cast<uint8_t>(GWCP::ID::DataPacket) << 7) | (number << 5) | payload;
        *target = pack;
        return 0;
    }

    uint8_t GWCP::GWCP_CLASS::CraftPacket_S(packet* target, GWCP::StatusPacketType type, uint8_t number, GWCP::DataStructType strtype)
    {
        //byte - status packet = |0|00|00|000 ==> first section is the ID, 2nd is Status Type, 3rd is number and last is to determine our target struct

        if(target == nullptr || number > 3)
            return 1;

        packet pack = 0;//Create an empty packet
        uint8_t raw_type = static_cast<uint8_t>(type);
        uint8_t raw_strtype = static_cast<uint8_t>(strtype);
        
        pack = (static_cast<uint8_t>(GWCP::ID::StatusPacket) << 7) | (raw_type << 5) | (number << 3) | raw_strtype;
        *target = pack;

        return 0;
    }



    //Read
    packet GWCP::GWCP_CLASS::ReadInitPacket()
    {
        
    }
    packet GWCP::GWCP_CLASS::ReadStatusPacket()
    {

    }
    packet GWCP::GWCP_CLASS::ReadDataPacket()
    {

    }
    


    //Send
    void GWCP::GWCP_CLASS::SendInitPacket(DataStructType type)
    {
        packet initPacket;

        if(CraftPacket_S(&initPacket, GWCP::StatusPacketType::Init, 0, type) > 0)
            return;

        Send(initPacket);

    }
    void GWCP::GWCP_CLASS::SendStatusPacket()
    {
        packet statusPacket;
    }
    void GWCP::GWCP_CLASS::SendDataPacket()
    {

    }

    void GWCP::GWCP_CLASS::ReceiveData(DataStructType type, void* structure)
    {

    }
    void GWCP::GWCP_CLASS::SendData(DataStructType type, void* structure)
    {
        
    }