#include "GWCP.h"

    //Helpers

    //TODO: redesign some parts of this niggerlicious function
    uint8_t GWCP::GWCP_CLASS::EncodePacket(GWCP::packet* target , const GWCP::Packet& packet)
    {

        if(target == nullptr)
            return 1;
        
        GWCP::packet pack = 0;//Create an empty packet

        //byte - data packet = |0|00|0 0000 ==> first section is the ID, 2nd one is the number (every struct has a maximum of 3 fields), the 3rd one is the payload
        if(packet.id == ID::DataPacket)
        {
            if(packet.packet.data.number > 3 || packet.packet.data.payload > 31)
                return 1;
        
            pack = (static_cast<uint8_t>(GWCP::ID::DataPacket) << 7) | (packet.packet.data.number << 5) | packet.packet.data.payload;
            *target = pack;

            return 0;
        }
        
        //byte - status packet = |0|00|00|000 ==> first section is the ID, 2nd is Status Type, 3rd is number and last is to determine our target struct
        if(packet.packet.status.number > 3 || (packet.packet.status.type == GWCP::StatusPacketType::Init && packet.packet.status.strtype == GWCP::DataStructType::NULL))
            return 1;
        
        pack = (static_cast<uint8_t>(GWCP::ID::StatusPacket) << 7) | (static_cast<uint8_t>(packet.packet.status.type) << 5) | (packet.packet.status.number << 3) | static_cast<uint8_t>(packet.packet.status.strtype);
        *target = pack;

        return 0;
    }

    uint8_t GWCP::GWCP_CLASS::DecodePacket(GWCP::Packet* target, const GWCP::packet& packet)
    {
        if(target == nullptr)
            return 1;

        GWCP::Packet temp_packet;

        if(IsDataPacket(packet)){
            temp_packet.id = GWCP::ID::DataPacket;
            temp_packet.packet.data.number = (0b01100000 & packet)>>5;
            temp_packet.packet.data.payload = (0b00011111 & packet);

            *target = temp_packet;
            return 0;
        }

        temp_packet.id = GWCP::ID::StatusPacket;
        temp_packet.packet.status.type = static_cast<GWCP::StatusPacketType>((0b01100000 & packet) >> 5);
        temp_packet.packet.status.number = (0b00011000 & packet)>>3;

        uint8_t strtype = (0b00000111 & packet);
        if(strtype > static_cast<uint8_t>(DataStructType::Max))
            return 1;

        temp_packet.packet.status.strtype = static_cast<GWCP::DataStructType>((0b00000111 & packet));

        *target = temp_packet;
        return 0;
        
    }

    bool GWCP::GWCP_CLASS::IsDataPacket(GWCP::packet packet){
        return packet>>7;
    }



    //Read
    GWCP::packet GWCP::GWCP_CLASS::ReadStatusPacket()
    {

    }
    GWCP::packet GWCP::GWCP_CLASS::ReadDataPacket()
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
    void GWCP::GWCP_CLASS::SendStatusPacket(GWCP::StatusPacketType type, uint8_t number = 0)
    {
        packet statusPacket;

        if(CraftPacket_S(&statusPacket, type, number) > 0)
            return;

        Send(statusPacket);
    }

    void GWCP::GWCP_CLASS::SendDataPacket(uint8_t number, uint8_t payload){
        packet dataPacket;

        if(CraftPacket_D(&dataPacket, number, payload) > 0)
            return;

        Send(dataPacket);
    }


    //Public Methods
    void GWCP::GWCP_CLASS::ReceiveData(DataStructType type, void* structure)
    {

    }
    void GWCP::GWCP_CLASS::SendData(DataStructType type, void* structure)
    {
        
    }