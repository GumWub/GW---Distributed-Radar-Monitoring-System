#include "GWCP.h"

    //constructor:
    GWCP::GWCP_CLASS::GWCP_CLASS(void (*send)(packet_t pack), packet_t (*receive)(), uint8_t priority):
    Send(send),
    Receive(receive),
    m_priority(priority),
    m_state(State::free)
    {
    }

    //TODO: Optimize?

    //======================Custom Codec==========================
    GWCP::status GWCP::GWCP_CLASS::EncodePacket(packet_t* target , const Packet& packet)
    {

        if(target == nullptr)
            return failure;
        
        packet_t pack = 0;//Create an empty packet

        //byte - data packet = |0|00|0 0000 ==> first section is the ID, 2nd one is the number (every struct has a maximum of 3 fields), the 3rd one is the payload
        if(packet.id == ID::DataPacket)
        {
            if(!IsValidPacket(packet))
                return failure;
        
            pack = (static_cast<uint8_t>(ID::DataPacket) << 7) | (packet.packet.data.number << 5) | packet.packet.data.payload;
            *target = pack;

            return success;
        }
        
        //byte - status packet = |0|00|00|000 ==> first section is the ID, 2nd is Status Type, 3rd is number and last is to determine our target struct
        if(!IsValidPacket(packet))
            return failure;
        
        pack = (static_cast<uint8_t>(ID::StatusPacket) << 7) | (static_cast<uint8_t>(packet.packet.status.type) << 5) | (packet.packet.status.number << 3) | static_cast<uint8_t>(packet.packet.status.strtype);
        *target = pack;

        return success;
    }
    GWCP::status GWCP::GWCP_CLASS::DecodePacket(Packet* target, const packet_t& packet)
    {
        if(target == nullptr)
            return failure;

        Packet temp_packet;

        if(IsDataPacket(packet)){
            temp_packet.id = ID::DataPacket;
            temp_packet.packet.data.number = (0b01100000 & packet)>>5;
            temp_packet.packet.data.payload = (0b00011111 & packet);

            if(!IsValidPacket(temp_packet))
                return failure;

            *target = temp_packet;
            return success;
        }

        temp_packet.id = ID::StatusPacket;
        temp_packet.packet.status.type = static_cast<StatusPacketType>((0b01100000 & packet) >> 5);
        temp_packet.packet.status.number = (0b00011000 & packet)>>3;
        temp_packet.packet.status.strtype = static_cast<DataStructType>((0b00000111 & packet));

        if(!IsValidPacket(temp_packet))
            return failure;

        *target = temp_packet;
        return success;
        
    }
    //============================================================

    //================Logical Packet Crafting Unit================
    GWCP::status GWCP::GWCP_CLASS::CraftPacket(Packet* target, const uint8_t& number, const payload_t& payload)
    {
        if(target == nullptr)
            return failure;
        
        Packet packet;

        packet.id = ID::DataPacket;

        packet.packet.data.number = number;
        packet.packet.data.payload = payload;

        if(!IsValidPacket(packet))
            return failure;
        *target = packet;
        return success;
    }
    GWCP::status GWCP::GWCP_CLASS::CraftPacket(Packet* target, const StatusPacketType& type, const DataStructType& strtype, const uint8_t& number)
    {
        if(target == nullptr)
            return failure;

        Packet packet;

        packet.id = ID::StatusPacket;

        packet.packet.status.type = type;
        packet.packet.status.number = number;
        packet.packet.status.strtype = strtype;


        if(!IsValidPacket(packet))
            return failure;

        *target = packet;
        return success;
    }
    //============================================================

    //Helpers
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

        if( ((packet.packet.status.type == StatusPacketType::WFC) && packet.packet.status.number != 0 ) || packet.packet.status.strtype == DataStructType::NULL || (packet.packet.status.strtype > DataStructType::Max) || packet.packet.status.number > 3)
            return false;

        return true;
    }



    //Read
    GWCP::status GWCP::GWCP_CLASS::ReceivePacket(Packet* target)
    {
        if(target == nullptr)
            return failure;

        packet_t packet = Receive();
        Packet temp_target;

        status res = DecodePacket(&temp_target, packet);

        if(res)
            return res;

        *target = temp_target;
        return res;
    }


    //Send
    GWCP::status GWCP::GWCP_CLASS::SendPacket(const DataStructType& strtype, StatusPacketType type, uint8_t number)
    {
        if(type == StatusPacketType::Init && number != m_priority)
            return failure;
        
        Packet logicalPacket;
        status res = CraftPacket(&logicalPacket, type, strtype, number);

        if(res)
            return res;//return failure

        packet_t packet;
        res = EncodePacket(&packet, logicalPacket);

        if(res)
            return res;//return failure

        Send(packet);
        return res;//return success
    }
    GWCP::status GWCP::GWCP_CLASS::SendPacket(const uint8_t& number, const uint8_t& payload)
    {
        Packet logicalPacket;
        status res = CraftPacket(&logicalPacket, number, payload);

        if(res)
            return res;//return failure

        packet_t packet;
        res = EncodePacket(&packet, logicalPacket);

        if(res)
            return res;//return failure

        Send(packet);
        return res;//return success
    }


    //Public Methods
    void GWCP::GWCP_CLASS::ReceiveData(DataStructType type, void* structure)
    {

    }
    void GWCP::GWCP_CLASS::SendData(DataStructType type, void* structure)
    {
        
    }