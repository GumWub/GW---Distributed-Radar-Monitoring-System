#include "GWCP.h"

    //Helpers

    //TODO: Optimize?
    uint8_t GWCP::GWCP_CLASS::EncodePacket(packet_t* target , const Packet& packet)
    {

        if(target == nullptr)
            return 1;
        
        packet_t pack = 0;//Create an empty packet

        //byte - data packet = |0|00|0 0000 ==> first section is the ID, 2nd one is the number (every struct has a maximum of 3 fields), the 3rd one is the payload
        if(packet.id == ID::DataPacket)
        {
            if(!IsValidPacket(packet))
                return 1;
        
            pack = (static_cast<uint8_t>(ID::DataPacket) << 7) | (packet.packet.data.number << 5) | packet.packet.data.payload;
            *target = pack;

            return 0;
        }
        
        //byte - status packet = |0|00|00|000 ==> first section is the ID, 2nd is Status Type, 3rd is number and last is to determine our target struct
        if(!IsValidPacket(packet))
            return 1;
        
        pack = (static_cast<uint8_t>(ID::StatusPacket) << 7) | (static_cast<uint8_t>(packet.packet.status.type) << 5) | (packet.packet.status.number << 3) | static_cast<uint8_t>(packet.packet.status.strtype);
        *target = pack;

        return 0;
    }

    uint8_t GWCP::GWCP_CLASS::DecodePacket(Packet* target, const packet_t& packet)
    {
        if(target == nullptr)
            return 1;

        Packet temp_packet;

        if(IsDataPacket(packet)){
            temp_packet.id = ID::DataPacket;
            temp_packet.packet.data.number = (0b01100000 & packet)>>5;
            temp_packet.packet.data.payload = (0b00011111 & packet);

            if(!IsValidPacket(temp_packet))
                return 1;

            *target = temp_packet;
            return 0;
        }

        temp_packet.id = ID::StatusPacket;
        temp_packet.packet.status.type = static_cast<StatusPacketType>((0b01100000 & packet) >> 5);
        temp_packet.packet.status.number = (0b00011000 & packet)>>3;
        temp_packet.packet.status.strtype = static_cast<DataStructType>((0b00000111 & packet));

        if(!IsValidPacket(temp_packet))
            return 1;

        *target = temp_packet;
        return 0;
        
    }

    uint8_t GWCP::GWCP_CLASS::CraftPacket(Packet* target, const uint8_t& number, const payload_t& payload)
    {
        if(target == nullptr)
            return 1;
        
        Packet packet;

        packet.id = ID::DataPacket;

        packet.packet.data.number = number;
        packet.packet.data.payload = payload;

        if(!IsValidPacket(packet))
            return 1;
        *target = packet;
        return 0;
    }
    uint8_t GWCP::GWCP_CLASS::CraftPacket(Packet* target, const StatusPacketType& type, const uint8_t& number, const DataStructType& strtype)
    {
        if(target == nullptr)
            return 1;

        Packet packet;

        packet.id = ID::StatusPacket;

        packet.packet.status.type = type;
        packet.packet.status.number = number;
        packet.packet.status.strtype = strtype;


        if(!IsValidPacket(packet))
            return 1;

        *target = packet;
        return 0;
    }

    bool GWCP::GWCP_CLASS::IsDataPacket(const packet_t& packet) const
    {
        return packet>>7;
    }

    bool GWCP::GWCP_CLASS::IsDataPacket(const Packet& packet) const
    {
        return static_cast<bool>(packet.id);
    }

    bool GWCP::GWCP_CLASS::IsValidPacket(const Packet& packet) const
    {
        if(IsDataPacket(packet))
        {
            if(packet.packet.data.number > 3 || packet.packet.data.payload > 31)
                return false;

            return true;
        }

        if( ((packet.packet.status.type != StatusPacketType::SREJ) && packet.packet.status.number != 0 ) || packet.packet.status.strtype == DataStructType::NULL || (packet.packet.status.strtype > DataStructType::Max) || packet.packet.status.number > 3)
            return false;

        return true;
    }



    //Read
    GWCP::packet_t GWCP::GWCP_CLASS::ReadStatusPacket()
    {

    }
    GWCP::packet_t GWCP::GWCP_CLASS::ReadDataPacket()
    {

    }
    


    //Send
    void GWCP::GWCP_CLASS::SendInitPacket(const Packet& packet)
    {
        packet_t initPacket;

        if(EncodePacket(&initPacket, packet) > 0)
            return;

        Send(initPacket);

    }
    void GWCP::GWCP_CLASS::SendStatusPacket(GWCP::StatusPacketType type, uint8_t number = 0)
    {
        packet_t statusPacket;

        //Encode

        Send(statusPacket);
    }

    void GWCP::GWCP_CLASS::SendDataPacket(uint8_t number, uint8_t payload){
        packet_t dataPacket;

        //Encode

        Send(dataPacket);
    }


    //Public Methods
    void GWCP::GWCP_CLASS::ReceiveData(DataStructType type, void* structure)
    {

    }
    void GWCP::GWCP_CLASS::SendData(DataStructType type, void* structure)
    {
        
    }