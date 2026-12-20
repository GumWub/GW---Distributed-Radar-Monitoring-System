#include "Index_handler.h"

int8_t Index::Increment(){
    if(step_index < limit+1)
    {
      ++step_index;
      return 1;
    }
    --step_index;
    isAscending = false;
    return -1;
}

int8_t Index::Decrement(){
    if(step_index > 1)
    {
      --step_index;
      return -1;
    }
            
    ++step_index;
    isAscending = true;
    return 1;
}
    
int8_t Index::HandleIndex(){
    if(isAscending)
        return Increment();
                
    return Decrement();
}

void Index::UpdateLimit(uint16_t new_limit){
    limit = new_limit;
}

uint16_t Index::GetIndex() const{
    return step_index;
}

Index::Index(uint16_t limit):
limit(limit)
{
}