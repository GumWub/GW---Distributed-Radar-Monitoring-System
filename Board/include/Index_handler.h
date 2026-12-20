#pragma once

#include <stdint.h>

class Index{
    
private:
    uint16_t limit;
    uint16_t step_index = 1;
    bool isAscending = false;

    int8_t Increment();
    int8_t Decrement();
    
public:
    int8_t HandleIndex();
    uint16_t GetIndex() const;
    void UpdateLimit(uint16_t new_limit);
    Index(uint16_t limit);
};