package gg.playit.api.model.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import gg.playit.api.model.enums.PortType;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AgentDefinedTunnelType(
    String name,
    String label,
    String description,
    PortType port_type,
    PortCountRule port_count,
    AgentTunnelSchema schema,
    Boolean allow_user_create
) {}
