/* eslint-disable  @typescript-eslint/no-explicit-any */
abstract class ApiBase {
	abstract _call(path: string, request: any): Promise<any>;
	async v1_tunnels_list(): Promise<ApiResultNoFail<AccountTunnelsV1>> {
		return await this._call("/v1/tunnels/list", {}) as ApiResultNoFail<AccountTunnelsV1>;
	}
	async v1_tunnels_create(req: ReqTunnelsCreateV1): Promise<ApiResult<ObjectId, TunnelCreateErrorV1>> {
		return await this._call("/v1/tunnels/create", req) as ApiResult<ObjectId, TunnelCreateErrorV1>;
	}
	async v1_schemas_get(req: ReqSchemasGetV1): Promise<ApiResult<SchemaData, SchemaGetError>> {
		return await this._call("/v1/schemas/get", req) as ApiResult<SchemaData, SchemaGetError>;
	}
	async v1_tunnels_alloc_restore(req: ReqTunnelsAllocRestoreV1): Promise<ApiResult<TunnelAllocRestoreV1, TunnelAllocRestoreErrorV1>> {
		return await this._call("/v1/tunnels/alloc-restore", req) as ApiResult<TunnelAllocRestoreV1, TunnelAllocRestoreErrorV1>;
	}
	async v1_tunnels_config(req: ReqTunnelsConfigV1): Promise<ApiResult<undefined, TunnelConfigError>> {
		return await this._call("/v1/tunnels/config", req) as ApiResult<undefined, TunnelConfigError>;
	}
	async v1_tunnels_propset(req: ReqTunnelsPropset): Promise<ApiResult<undefined, TunnelPropSetError>> {
		return await this._call("/v1/tunnels/propset", req) as ApiResult<undefined, TunnelPropSetError>;
	}
	async v1_tunnels_regionset(req: ReqTunnelsRegionsetV1): Promise<ApiResult<ObjectId, TunnelRegionsetErrorV1>> {
		return await this._call("/v1/tunnels/regionset", req) as ApiResult<ObjectId, TunnelRegionsetErrorV1>;
	}
	async v1_tunnels_typeset(req: ReqTunnelsTypeset): Promise<ApiResult<undefined, TunnelTypeSetError>> {
		return await this._call("/v1/tunnels/typeset", req) as ApiResult<undefined, TunnelTypeSetError>;
	}
	async v1_agents_rundata(): Promise<ApiResultNoFail<AgentRunDataV1>> {
		return await this._call("/v1/agents/rundata", {}) as ApiResultNoFail<AgentRunDataV1>;
	}
	async v1_agents_details(): Promise<ApiResultNoFail<AgentDetailsV1>> {
		return await this._call("/v1/agents/details", {}) as ApiResultNoFail<AgentDetailsV1>;
	}
	async v1_agents_config_set(req: ReqAgentsConfigSetV1): Promise<ApiResult<AgentTunnelConfig, AgentConfigSetError>> {
		return await this._call("/v1/agents/config/set", req) as ApiResult<AgentTunnelConfig, AgentConfigSetError>;
	}
	async info_pops(): Promise<ApiResultNoFail<PlayitPops>> {
		return await this._call("/info/pops", {}) as ApiResultNoFail<PlayitPops>;
	}
	async info_regions(): Promise<ApiResultNoFail<PlayitRegions>> {
		return await this._call("/info/regions", {}) as ApiResultNoFail<PlayitRegions>;
	}
	async login_signin(req: ReqLoginSignin): Promise<ApiResult<WebSession, SigninFail>> {
		return await this._call("/login/signin", req) as ApiResult<WebSession, SigninFail>;
	}
	async login_apply(req: ReqLoginApply): Promise<ApiResultNoFail<WebSession>> {
		return await this._call("/login/apply", req) as ApiResultNoFail<WebSession>;
	}
	async login_clearcookie(): Promise<ApiResultNoFail<ClearWebSession>> {
		return await this._call("/login/clearcookie", {}) as ApiResultNoFail<ClearWebSession>;
	}
	async login_create_guest(): Promise<ApiResult<WebSession, LoginCreateGuestError>> {
		return await this._call("/login/create/guest", {}) as ApiResult<WebSession, LoginCreateGuestError>;
	}
	async login_guest(): Promise<ApiResult<WebSession, GuestLoginError>> {
		return await this._call("/login/guest", {}) as ApiResult<WebSession, GuestLoginError>;
	}
	async login_reset_password(req: ReqLoginResetPassword): Promise<ApiResult<WebSession, PasswordResetError>> {
		return await this._call("/login/reset/password", req) as ApiResult<WebSession, PasswordResetError>;
	}
	async login_reset_send(req: ReqLoginResetSend): Promise<ApiResultNoFail<undefined>> {
		return await this._call("/login/reset/send", req) as ApiResultNoFail<undefined>;
	}
	async tunnels_create(req: ReqTunnelsCreate): Promise<ApiResult<ObjectId, TunnelCreateError>> {
		return await this._call("/tunnels/create", req) as ApiResult<ObjectId, TunnelCreateError>;
	}
	async tunnels_list(req: ReqTunnelsList): Promise<ApiResultNoFail<AccountTunnels>> {
		return await this._call("/tunnels/list", req) as ApiResultNoFail<AccountTunnels>;
	}
	async tunnels_update(req: ReqTunnelsUpdate): Promise<ApiResult<undefined, UpdateError>> {
		return await this._call("/tunnels/update", req) as ApiResult<undefined, UpdateError>;
	}
	async tunnels_delete(req: ReqTunnelsDelete): Promise<ApiResult<undefined, DeleteError>> {
		return await this._call("/tunnels/delete", req) as ApiResult<undefined, DeleteError>;
	}
	async tunnels_rename(req: ReqTunnelsRename): Promise<ApiResult<undefined, TunnelRenameError>> {
		return await this._call("/tunnels/rename", req) as ApiResult<undefined, TunnelRenameError>;
	}
	async tunnels_firewall_assign(req: ReqTunnelsFirewallAssign): Promise<ApiResult<undefined, TunnelsFirewallAssignError>> {
		return await this._call("/tunnels/firewall/assign", req) as ApiResult<undefined, TunnelsFirewallAssignError>;
	}
	async tunnels_ratelimit(req: ReqTunnelsRatelimit): Promise<ApiResult<undefined, TunnelRatelimitError>> {
		return await this._call("/tunnels/ratelimit", req) as ApiResult<undefined, TunnelRatelimitError>;
	}
	async tunnels_enable(req: ReqTunnelsEnable): Promise<ApiResult<undefined, TunnelEnableError>> {
		return await this._call("/tunnels/enable", req) as ApiResult<undefined, TunnelEnableError>;
	}
	async tunnels_cve_list(req: ReqTunnelsCveList): Promise<ApiResultNoFail<TunnelCveDiscoveries>> {
		return await this._call("/tunnels/cve/list", req) as ApiResultNoFail<TunnelCveDiscoveries>;
	}
	async tunnels_cve_resolve(req: ReqTunnelsCveResolve): Promise<ApiResult<undefined, TunnelCveResolveError>> {
		return await this._call("/tunnels/cve/resolve", req) as ApiResult<undefined, TunnelCveResolveError>;
	}
	async claim_setup(req: ReqClaimSetup): Promise<ApiResult<ClaimSetupResponse, ClaimSetupError>> {
		return await this._call("/claim/setup", req) as ApiResult<ClaimSetupResponse, ClaimSetupError>;
	}
	async claim_exchange(req: ReqClaimExchange): Promise<ApiResult<AgentSecretKey, ClaimExchangeError>> {
		return await this._call("/claim/exchange", req) as ApiResult<AgentSecretKey, ClaimExchangeError>;
	}
	async agents_rename(req: ReqAgentsRename): Promise<ApiResult<undefined, AgentRenameError>> {
		return await this._call("/agents/rename", req) as ApiResult<undefined, AgentRenameError>;
	}
	async agents_routing_set(req: ReqAgentsRoutingSet): Promise<ApiResult<undefined, AgentRoutingSetError>> {
		return await this._call("/agents/routing/set", req) as ApiResult<undefined, AgentRoutingSetError>;
	}
	async agents_routing_get(req: ReqAgentsRoutingGet): Promise<ApiResult<AgentRouting, AgentRoutingGetError>> {
		return await this._call("/agents/routing/get", req) as ApiResult<AgentRouting, AgentRoutingGetError>;
	}
	async agents_rundata(): Promise<ApiResultNoFail<AgentRunData>> {
		return await this._call("/agents/rundata", {}) as ApiResultNoFail<AgentRunData>;
	}
	async domains_list(): Promise<ApiResultNoFail<Domains>> {
		return await this._call("/domains/list", {}) as ApiResultNoFail<Domains>;
	}
	async shop_prices(): Promise<ApiResultNoFail<ShopPrices>> {
		return await this._call("/shop/prices", {}) as ApiResultNoFail<ShopPrices>;
	}
	async shop_availability_custom_domain(req: ReqShopAvailabilityCustomDomain): Promise<ApiResultNoFail<IsAvailable>> {
		return await this._call("/shop/availability/custom_domain", req) as ApiResultNoFail<IsAvailable>;
	}
	async proto_register(req: ReqProtoRegister): Promise<ApiResult<SignedAgentKey, ProtoRegisterError>> {
		return await this._call("/proto/register", req) as ApiResult<SignedAgentKey, ProtoRegisterError>;
	}
	async charge_get(req: ReqChargeGet): Promise<ApiResult<ChargeDetails, ChargeGetError>> {
		return await this._call("/charge/get", req) as ApiResult<ChargeDetails, ChargeGetError>;
	}
	async charge_refund(req: ReqChargeRefund): Promise<ApiResult<undefined, ChargeRefundError>> {
		return await this._call("/charge/refund", req) as ApiResult<undefined, ChargeRefundError>;
	}
	async proto_mtu_submit(req: ReqProtoMtuSubmit): Promise<ApiResult<ProtoMtuSubmit, ProtoMtuSubmitError>> {
		return await this._call("/proto/mtu_submit", req) as ApiResult<ProtoMtuSubmit, ProtoMtuSubmitError>;
	}
	async query_region(req: ReqQueryRegion): Promise<ApiResult<QueryRegion, QueryRegionError>> {
		return await this._call("/query/region", req) as ApiResult<QueryRegion, QueryRegionError>;
	}
	async health(): Promise<ApiResultNoFail<HealthResponse>> {
		return await this._call("/health", {}) as ApiResultNoFail<HealthResponse>;
	}
	async status_page(): Promise<ApiResultNoFail<StatusPage>> {
		return await this._call("/status-page", {}) as ApiResultNoFail<StatusPage>;
	}
}
export default ApiBase;

export type ApiResponseError = { type: "validation", message: String }
	| { type: "path-not-found", message: PathNotFound }
	| { type: "auth", message: AuthError }
	| { type: "internal", message: ApiInternalError }
	| { type: "origin-unavailable", message: OriginUnavailable }
	| { type: "challenge-required", message: ChallengeRequired };

export type String = string;

export type PathNotFound = {
	path: String;
};

export type AuthError = "AuthRequired"
	| "InvalidHeader"
	| "InvalidSignature"
	| "InvalidTimestamp"
	| "InvalidApiKey"
	| "InvalidAgentKey"
	| "SessionExpired"
	| "InvalidAuthType"
	| "ScopeNotAllowed"
	| "NoLongerValid"
	| "GuestAccountNotAllowed"
	| "EmailMustBeVerified"
	| "AccountDoesNotExist"
	| "AdminOnly"
	| "InvalidToken"
	| "TotpRequired"
	| "NotAllowedWithReadOnly"
	| "DefaultAgentBlocked"
	| "AgentNotSelfManaged"
	| "SelfManagedAgentCanOnlyAffectSelf"
	| "AccountNotAuthorized"
	| "ApiKeyScopeRequiresPremium";

export type ApiInternalError = {
	trace_id: String;
};

export type OriginUnavailable = {
	ray_id: String;
};

export type ChallengeRequired = {
	ray_id: String;
	challenge_url: String;
};

export type ApiResult<S, F> = { status: "success", data: S } | { status: "fail", data: F } | { status: "error", data: ApiResponseError };
export type ApiResultNoFail<S> = { status: "success", data: S } | { status: "error", data: ApiResponseError };
export type Option<T> = T | null;
export type Arc<T> = T;
export type Box<T> = T;
export type Vec<T> = T[];

export type ReqTunnelsListV1 = object;

export type AccountTunnelsV1 = {
	tunnels: Vec<AccountTunnelV1>;
};

export type AccountTunnelV1 = {
	id: Uuid;
	created_at: DateTimeUtc;
	name: Option<String>;
	user_enabled: bool;
	disabled_by_admin: bool;
	offline_reasons: Option<Vec<AccountTunnelOfflineReason>>;
	tunnel_type: Option<TunnelType>;
	agent_tunnel_type?: Option<String>;
	port_type: PortType;
	port_count: u16;
	firewall_id: Option<Uuid>;
	props: AccountTunnelProps;
	origin: AccountTunnelOrigin;
	port_allocation_requests: Vec<PortAllocationRequest>;
	allocation_deleted?: Option<DeletedAllocation>;
	public_allocations: Vec<PublicAllocation>;
	connect_addresses: Vec<ConnectAddress>;
	region_change?: Option<RegionChangeV1>;
	nethernet_token?: Option<String>;
};

export type Uuid = string;

export type DateTimeUtc = string;

export type bool = boolean;

export type AccountTunnelOfflineReason = "OriginNotSet"
	| "AgentDisabled"
	| "AgentOverLimit"
	| "RequiresTunnelDescription"
	| "TunnelDisabledByAdmin"
	| "TunnelDisabledByUser"
	| "PublicAllocationMissing"
	| "PublicAllocationPending"
	| "SubscriptionNotStarted"
	| "SubscriptionEnded"
	| "FirewallRequiresPremium"
	| "FirewallOverLimit"
	| "CveDiscoveryUnresolved";

export type TunnelType = "minecraft-java"
	| "minecraft-bedrock"
	| "nethernet"
	| "nethernet-with-signaling"
	| "valheim"
	| "terraria"
	| "starbound"
	| "rust"
	| "7days"
	| "unturned"
	| "https"
	| "hytale"
	| "project-zomboid"
	| "vintage-story"
	| "mc-simple-voice-chat"
	| "ssh"
	| "beam-mp"
	| "left-4-dead-2"
	| "veloren"
	| "scp-secret-laboratory"
	| "necesse"
	| "killing-floor"
	| "garrys-mod"
	| "factorio"
	| "palworld";

export type PortType = "tcp"
	| "udp"
	| "both";

export type u16 = number;

export type AccountTunnelProps = {
	hostname_verify_level: HostnameVerifyLevel;
	app_protect_level: u32;
	http_firewall_ignore_acme: bool;
	playit_cve_detect_action?: Option<CveDetectAction>;
	playit_cve_detect_threshold?: Option<CveDetectCertainty>;
};

export type HostnameVerifyLevel = "None"
	| "NoRawIp"
	| "NoAutoName";

export type u32 = number;

export type CveDetectAction = "NoAction"
	| "Notify"
	| "NotifyAndDisable";

export type CveDetectCertainty = "Possible"
	| "Likely"
	| "Confirmed";

export type AccountTunnelOrigin = { type: "not-set", details: TunnelOriginNotSet }
	| { type: "agent", details: TunnelToAgent };

export type TunnelOriginNotSet = {
	agent_config: Option<HasAgentConfig>;
};

export type HasAgentConfig = {
	config_schema_id: Uuid;
	config_data: AgentTunnelConfig;
};

export type AgentTunnelConfig = {
	fields?: Vec<AgentTunnelAttr>;
};

export type AgentTunnelAttr = {
	name: String;
	value: String;
};

export type TunnelToAgent = {
	agent_id: Uuid;
	name: String;
	config_schema_id: Uuid;
	config_data: AgentTunnelConfig;
	config_invalid: Option<InvalidTunnelConfig>;
};

export type InvalidTunnelConfig = {
	agent_schema_id: Uuid;
	current_schema: ConfigSchema;
	target_schema: Option<ConfigSchema>;
	error?: Option<AgentSchemaValidationError>;
};

export type ConfigSchema = {
	fields: { [key in String]: ConfigSchemaField };
};

export type ConfigSchemaField = {
	label?: Option<String>;
	description?: Option<String>;
	value_type: AgentTunnelAttrType;
	allow_null: bool;
	default_value?: Option<String>;
	variants?: Option<Vec<String>>;
	control?: FieldControl;
};

export type AgentTunnelAttrType = "Ip"
	| "Ip4"
	| "Ip6"
	| "SockAddr"
	| "SockAddr4"
	| "SockAddr6"
	| "Port"
	| "U64"
	| "I64"
	| "Boolean"
	| "String";

export type FieldControl = "user_controlled"
	| "user_shared"
	| "user_readonly"
	| "hidden";

export type AgentSchemaValidationError = { error: "NoSchemaFound", field: null }
	| { error: "TooManyFields", field: null }
	| { error: "TunnelTypeNotSupported", field: TunnelEndpointPortRequirements }
	| { error: "UnknownField", field: String }
	| { error: "MissingRequiredField", field: String }
	| { error: "InvalidValueForType", field: String }
	| { error: "ValueNotInVariants", field: String }
	| { error: "AgentTunnelTypeNotSupported", field: String }
	| { error: "FieldRepeated", field: String };

export type TunnelEndpointPortRequirements = {
	tunnel_type: Option<TunnelType>;
	port_type: PortType;
	port_count: u16;
};

export type PortAllocationRequest = {
	id: Uuid;
	status: PortAllocationStatus;
	region: PlayitNetwork;
	public_port?: Option<u16>;
	public_ip?: Option<IpAddr>;
	replaces_alloc_id?: Option<Uuid>;
};

export type PortAllocationStatus = "Pending"
	| "RanOutOfPorts"
	| "PublicPortNotAvailable"
	| "NoPortsAvailableOnIp"
	| "AccountPortLimitReached"
	| string;

export type PlayitNetwork = "global"
	| "north-america"
	| "europe"
	| "asia"
	| "india"
	| "south-america"
	| "chile"
	| "seattle-washington"
	| "california"
	| "denver-colorado"
	| "dallas-texas"
	| "chicago-illinois"
	| "new-york"
	| "miami"
	| "atlanta"
	| "united-kingdom"
	| "germany"
	| "sweden"
	| "poland"
	| "romania"
	| "_Test"
	| "japan"
	| "australia"
	| "stage-seattle"
	| "stage-frankfurt"
	| "_Reserved3"
	| "_Reserved4"
	| "_Reserved5"
	| "_Reserved6"
	| "_Reserved7"
	| "_Reserved8";

export type IpAddr = string;

export type DeletedAllocation = {
	alloc_id: Uuid;
	ip_region: PlayitNetwork;
	ip: IpAddr;
	port: u16;
	port_count: u16;
	port_type: PortType;
	created_at: DateTimeUtc;
	removed_at: DateTimeUtc;
};

export type PublicAllocation = { type: "PortAllocation", details: PortAllocation }
	| { type: "Gateway", details: GatewayAllocation };

export type PortAllocation = {
	alloc_id: Uuid;
	ip_region: PlayitNetwork;
	ip_hostname: String;
	auto_domain: String;
	ip: IpAddr;
	port: u16;
	port_count: u16;
	port_type: PortType;
	expire_notice: Option<ExpireNotice>;
	replaces_alloc_id?: Option<Uuid>;
	scheduled_removal_at?: Option<DateTimeUtc>;
};

export type ExpireNotice = {
	disable_at: DateTimeUtc;
	remove_at: DateTimeUtc;
	reason: DisabledReason;
};

export type DisabledReason = "requires-premium"
	| "over-port-limit";

export type GatewayAllocation = {
	id: Option<Uuid>;
	hostname: String;
	region: PlayitNetwork;
};

export type ConnectAddress = { type: "addr4", value: ConnectAddr4 }
	| { type: "addr6", value: ConnectAddr6 }
	| { type: "ip4", value: ConnectIp4 }
	| { type: "ip6", value: ConnectIp6 }
	| { type: "auto", value: ConnectAutoName }
	| { type: "domain", value: ConnectDomain };

export type ConnectAddr4 = {
	address: SocketAddrV4;
	source: ConnectAddressSource;
};

export type SocketAddrV4 = string;

export type ConnectAddressSource = { resource: "port-allocation", id: Uuid }
	| { resource: "gateway", id: Uuid };

export type ConnectAddr6 = {
	address: SocketAddrV6;
	source: ConnectAddressSource;
};

export type SocketAddrV6 = string;

export type ConnectIp4 = {
	address: Ipv4Addr;
	default_port: u16;
	source: ConnectAddressSource;
};

export type Ipv4Addr = string;

export type ConnectIp6 = {
	address: Ipv6Addr;
	default_port: u16;
	source: ConnectAddressSource;
};

export type Ipv6Addr = string;

export type ConnectAutoName = {
	address: String;
	source: ConnectAddressSource;
};

export type ConnectDomain = {
	id: Uuid;
	domain: String;
	address: String;
	mode: DomainMode;
	source: ConnectAddressSource;
};

export type DomainMode = "Ip"
	| "Srv"
	| "SrvAndIp"
	| "Hostname";

export type RegionChangeV1 = { state: "allocating", details: RegionChangeAllocating }
	| { state: "overlapping", details: RegionChangeOverlapping };

export type RegionChangeAllocating = {
	request_id: Uuid;
	target_region: PlayitNetwork;
	status: PortAllocationStatus;
};

export type RegionChangeOverlapping = {
	old_alloc_id: Uuid;
	new_alloc_id: Uuid;
	new_region: PlayitNetwork;
	old_region: PlayitNetwork;
	old_removed_at: DateTimeUtc;
};

export type Undefined = undefined;

export type ReqTunnelsCreateV1 = {
	name: String;
	protocol: TunnelProtocol;
	origin: AccountTunnelOriginCreate;
	endpoint: CreateTunnelEndpoint;
	enabled?: bool;
	firewall_id?: Option<Uuid>;
};

export type TunnelProtocol = { type: "tunnel-type", details: TunnelType }
	| { type: "raw-ports", details: TunnelProtocolRawPorts }
	| { type: "agent-tunnel-type", details: TunnelProtocolAgentTunnelType };

export type TunnelProtocolRawPorts = {
	port_type: PortType;
	port_count: u16;
	software_description: String;
};

export type TunnelProtocolAgentTunnelType = {
	name: String;
	port_type: PortType;
	port_count: u16;
};

export type AccountTunnelOriginCreate = { type: "agent", data: AgentOrigin };

export type AgentOrigin = {
	agent_id: Option<Uuid>;
	config?: AgentTunnelConfig;
};

export type CreateTunnelEndpoint = { type: "gateway", details: UseGateway }
	| { type: "dedicated-ip", details: UseAllocDedicatedIp }
	| { type: "shared-ip", details: UseAllocSharedIp }
	| { type: "region", details: UseAllocRegion }
	| { type: "port-allocation", details: Uuid };

export type UseGateway = {
	gateway_id: Uuid;
};

export type UseAllocDedicatedIp = {
	ip_hostname: String;
	port: Option<u16>;
};

export type UseAllocSharedIp = {
	ip_hostname: String;
	port: Option<u16>;
};

export type UseAllocRegion = {
	region: PlayitNetwork;
	port: Option<u16>;
};

export type ObjectId = {
	id: Uuid;
};

export type TunnelCreateErrorV1 = "AgentNotFound"
	| "InvalidAgentId"
	| "DedicatedIpNotFound"
	| "PortAllocNotFound"
	| "InvalidIpHostname"
	| "InvalidPortCount"
	| "RequiresVerifiedAccount"
	| "RegionNotSupported"
	| "InvalidTunnelConfig"
	| "FirewallNotFound"
	| "PortAllocDoesNotMatchPortDetails"
	| "RegionRequiresPlayitPremium"
	| "PortAllocCurrentlyAssigned"
	| "PublicPortRequiresPlayitPremium"
	| "AgentVersionTooOld"
	| "RequiresPlayitPremium"
	| "EndpointDoesNotSupportProtocol"
	| "AccountHasFlaggedTunnel"
	| "InvalidGatewayId"
	| "GatewayAlreadyHasTunnelType"
	| "GatewayDoesNotSupportTunnelType"
	| "TunnelTypeBlockedOnRegion"
	| "AccountTunnelLimitReached"
	| "AccountUnassignedTunnelLimitReached"
	| "AgentDoesNotAllowTunnelType"
	| "FieldNotEditable"
	| "AgentTunnelTypeRequiresAgent"
	| "AgentTunnelTypeNotFound"
	| "AgentVersionNeedsNewRelease";

export type ReqSchemasGetV1 = {
	id: Uuid;
};

export type SchemaData = {
	id: Uuid;
	details: AgentSchema;
};

export type AgentSchema = {
	default_schema?: Option<ConfigSchema>;
	schemas?: Vec<AgentSchemaForTunnelType>;
	only_explicit_schemas?: bool;
	allow_user_tunnel_create?: bool;
	agent_tunnel_types?: Vec<AgentDefinedTunnelType>;
	agent_config_schema?: Option<ConfigSchema>;
};

export type AgentSchemaForTunnelType = {
	tunnel_type: AgentSchemaTunnelType;
	schema?: Option<ConfigSchema>;
	allow_user_create?: Option<bool>;
};

export type AgentSchemaTunnelType = { name: "custom-tcp", details: AgentTunnelTypeSupportedPorts }
	| { name: "custom-udp", details: AgentTunnelTypeSupportedPorts }
	| { name: "custom-both", details: AgentTunnelTypeSupportedPorts }
	| { name: "tunnel-type", details: TunnelType };

export type AgentTunnelTypeSupportedPorts = {
	min: u16;
	max: u16;
};

export type AgentDefinedTunnelType = {
	name: String;
	label: String;
	description?: Option<String>;
	port_type: PortType;
	port_count: PortCountRule;
	schema?: Option<ConfigSchema>;
	allow_user_create?: Option<bool>;
};

export type PortCountRule = { type: "fixed", details: u16 }
	| { type: "range", details: AgentTunnelTypeSupportedPorts }
	| { type: "options", details: Vec < u16 > }
	| { type: "any", details: null };

export type SchemaGetError = "SchemaNotFound";

export type ReqTunnelsAllocRestoreV1 = {
	tunnel_id: Uuid;
	region?: Option<PlayitNetwork>;
	allow_port_change?: bool;
};

export type TunnelAllocRestoreV1 = {
	request_id: Uuid;
	region: PlayitNetwork;
	public_port: Option<u16>;
};

export type TunnelAllocRestoreErrorV1 = "RequiresPlayitPremium"
	| "TunnelNotFound"
	| "AllocationExists"
	| "NoPreviousAllocation"
	| "RegionNotSupported"
	| "RestoreNotSupportedForTunnel"
	| "PortNotAvailableInRegion";

export type ReqTunnelsConfigV1 = {
	tunnel_id: Uuid;
	new_agent_id: Option<Uuid>;
	new_config: Option<AgentTunnelConfig>;
};

export type TunnelConfigError = { error: "TunnelNotFound", details: null }
	| { error: "AgentNotFound", details: null }
	| { error: "AgentVersionUnknown", details: null }
	| { error: "CannotConfigTunnelWithoutAgent", details: null }
	| { error: "SelfManagedAgentCannotReassignTunnel", details: null }
	| { error: "InvalidConfig", details: AgentSchemaValidationError }
	| { error: "ConfigNotCompatibleWithAgent", details: null }
	| { error: "NothingToUpdate", details: null }
	| { error: "AgentDoesNotAllowTunnelType", details: null }
	| { error: "FieldNotEditable", details: String }
	| { error: "AgentVersionNeedsNewRelease", details: null };

export type ReqTunnelsPropset = {
	tunnel_id: Uuid;
	details: PropsetDetails;
};

export type PropsetDetails = { type: "hostname_verify_level", value: HostnameVerifyLevel }
	| { type: "app_protect_level", value: u32 }
	| { type: "http_firewall_ignore_acme", value: bool }
	| { type: "custom_tunnel_details", value: String }
	| { type: "playit_cve_detect_action", value: Option < CveDetectAction > }
	| { type: "playit_cve_detect_threshold", value: Option < CveDetectCertainty > };

export type TunnelPropSetError = "RequiresPremium"
	| "TunnelNotFound"
	| "PropertyValueNotSupportedForTunnelType"
	| "PropertyValueInvalid";

export type ReqTunnelsRegionsetV1 = {
	tunnel_id: Uuid;
	region: PlayitNetwork;
	allow_port_change: bool;
};

export type TunnelRegionsetErrorV1 = "RequiresPlayitPremium"
	| "TunnelNotFound"
	| "RegionNotSupported"
	| "AlreadyInRegion"
	| "RegionChangePending"
	| "NoCurrentAllocation"
	| "RegionChangeNotSupportedForTunnel";

export type ReqTunnelsTypeset = {
	tunnel_id: Uuid;
	tunnel_type: TunnelType;
};

export type TunnelTypeSetError = "RequiresPremium"
	| "TunnelNotFound"
	| "TunnelHasInvalidSettingsForType"
	| "CannotChangeTunnelType"
	| "AgentDoesNotAllowTunnelType"
	| "SavedFieldNotEditableForType"
	| "AgentVersionNeedsNewRelease";

export type ReqAgentsRundataV1 = object;

export type AgentRunDataV1 = {
	agent_id: Uuid;
	tunnels: Vec<AgentTunnelV1>;
	pending: Vec<AgentPendingTunnelV1>;
	notices: Vec<AgentNotice>;
	permissions: AgentPermissions;
};

export type AgentTunnelV1 = {
	id: Uuid;
	internal_id: u64;
	name: String;
	display_address: String;
	port_type: PortType;
	port_count: u16;
	tunnel_type: Option<String>;
	agent_tunnel_type?: Option<String>;
	tunnel_type_display: String;
	agent_config: AgentTunnelConfig;
	disabled_reason: Option<String>;
};

export type u64 = number;

export type AgentPendingTunnelV1 = {
	id: Uuid;
	name: String;
	tunnel_type: Option<String>;
	agent_tunnel_type?: Option<String>;
	tunnel_type_display: String;
	port_type: PortType;
	port_count: u16;
	status_msg: String;
};

export type AgentNotice = {
	priority: AgentNoticePriority;
	message: String;
	resolve_link: Option<String>;
};

export type AgentNoticePriority = "Critical"
	| "High"
	| "Low";

export type AgentPermissions = {
	is_self_managed: bool;
	has_premium: bool;
	account_status: AccountStatus;
};

export type AccountStatus = "guest"
	| "email-not-verified"
	| "verified";

export type ReqAgentsDetailsV1 = object;

export type AgentDetailsV1 = {
	config: AgentConfigValues;
	account: AgentAccountDetails;
};

export type AgentConfigValues = {
	schema_id: Option<Uuid>;
	values: AgentTunnelConfig;
	invalid: Option<AgentConfigInvalid>;
};

export type AgentConfigInvalid = { reason: "DoesNotFitSchema", details: AgentSchemaValidationError }
	| { reason: "FormatNotSupported", details: i32 }
	| { reason: "Unreadable", details: null };

export type i32 = number;

export type AgentAccountDetails = {
	account_id: u64;
	account_status: AccountStatus;
	has_premium: bool;
	agent_is_self_managed: bool;
	features: AgentAccountFeatures;
};

export type AgentAccountFeatures = {
	https_tunnels: bool;
	regional_tunnels: bool;
	unprotected_tcp_tunnels: bool;
};

export type ReqAgentsConfigSetV1 = {
	agent_id?: Option<Uuid>;
	config: AgentTunnelConfig;
};

export type AgentConfigSetError = { error: "MissingAgentId", details: null }
	| { error: "AgentNotFound", details: null }
	| { error: "AgentVersionUnknown", details: null }
	| { error: "FieldNotEditable", details: String }
	| { error: "InvalidConfig", details: AgentSchemaValidationError }
	| { error: "AgentVersionNeedsNewRelease", details: null }
	| { error: "SavedConfigFormatNotSupported", details: null };

export type ReqInfoPops = object;

export type PlayitPops = {
	pops: Vec<Pop>;
	regions: Vec<PlayitNetwork>;
};

export type Pop = {
	pop: PlayitPop;
	name: String;
	region: PlayitNetwork;
	online: bool;
	ip4_premium: bool;
};

export type PlayitPop = "Any"
	| "USLosAngeles"
	| "USSeattle"
	| "USDallas"
	| "USMiami"
	| "USChicago"
	| "USNewJersey"
	| "CanadaToronto"
	| "Mexico"
	| "BrazilSaoPaulo"
	| "Spain"
	| "London"
	| "Germany"
	| "Poland"
	| "Sweden"
	| "IndiaDelhi"
	| "IndiaMumbai"
	| "IndiaBangalore"
	| "Singapore"
	| "Tokyo"
	| "Sydney"
	| "SantiagoChile"
	| "Israel"
	| "Romania"
	| "USNewYork"
	| "USDenver"
	| "Staging"
	| "USAtlanta"
	| "StageSeattle"
	| "StageFrankfurt";

export type ReqInfoRegions = object;

export type PlayitRegions = {
	groups: Vec<RegionGroup>;
	regions: Vec<RegionInfo>;
	datacenters: Vec<DatacenterInfo>;
};

export type RegionGroup = {
	id: PlayitRegionGroup;
	title: String;
};

export type PlayitRegionGroup = "global"
	| "north-america"
	| "europe"
	| "asia"
	| "south-america"
	| "oceania";

export type RegionInfo = {
	id: PlayitNetwork;
	required_tier: RegionPaymentTier;
	group_id: PlayitRegionGroup;
	title: String;
	routing_title: String;
	datacenter_ids: Vec<u32>;
	min_agent_version: Option<String>;
	allows_unprotected_tcp: bool;
};

export type RegionPaymentTier = "free"
	| "playit-premium";

export type DatacenterInfo = {
	id: u32;
	region: PlayitNetwork;
	name: PlayitDataCenter;
	title: String;
	lat: f64;
	lon: f64;
};

export type PlayitDataCenter = "SameDc"
	| "FremontCa"
	| "Atlanta"
	| "Stockholm"
	| "Tokyo"
	| "Singapore"
	| "Sydney"
	| "SaoPaulo"
	| "Warsaw"
	| "Mumbai"
	| "Santiago"
	| "Frankfurt"
	| "Madrid"
	| "London"
	| "Bucharest"
	| "LosAngeles"
	| "NewYork"
	| "Seattle"
	| "Denver"
	| "Dallas"
	| "Miami"
	| "Chicago"
	| "StageSeattle"
	| "StageFrankfurt"
	| "_LosAngeles1"
	| "_TelAviv1"
	| "_Chicago1"
	| "_Dallas1"
	| "_MexicoCity1"
	| "_Miami1"
	| "_SeattleStage1"
	| "_SingaporeStage1"
	| "_Toronto1"
	| "_London1"
	| "_Amsterdam1"
	| "_FrankfurtStage1"
	| "_Paris1"
	| "_Seoul1"
	| "_Madrid1"
	| "_Melbourne1"
	| "_LasVegas1"
	| "_Mumbai1"
	| "_KansasCity1"
	| "_Honolulu1"
	| "_Dallas2"
	| "_NewYork1"
	| "_Miami2"
	| "_Bangalore1"
	| "_Delhi1";

export type f64 = number;

export type ReqLoginSignin = LoginCredentials;

export type LoginCredentials = {
	email: String;
	password: String;
};

export type WebSession = {
	session_key: String;
	auth: WebAuthToken;
};

export type WebAuthToken = {
	update_version: u32;
	account_id: u64;
	timestamp: u64;
	account_status: AccountStatus;
	totp_status: TotpStatus;
	admin_id: Option<u64>;
	admin_review_id: Option<u64>;
	read_only: bool;
	show_admin: bool;
};

export type TotpStatus = { status: "required" }
	| { status: "not-setup" }
	| { status: "signed" } & SignedEpoch;

export type SignedEpoch = {
	epoch_sec: u32;
};

export type SigninFail = "IncorrectCredentials"
	| "AccountBanned";

export type ReqLoginApply = {
	token: String;
};

export type ReqLoginClearcookie = object;

export type ClearWebSession = object;

export type ReqLoginCreateGuest = object;

export type LoginCreateGuestError = "Blocked"
	| "NoLongerSupported";

export type ReqLoginGuest = object;

export type GuestLoginError = "AccountIsNotGuest";

export type ReqLoginResetPassword = {
	email: String;
	reset_code: String;
	new_password: String;
};

export type PasswordResetError = "ResetCodeExpired"
	| "InvalidResetCode"
	| "InvalidNewPassword";

export type ReqLoginResetSend = {
	email: String;
};

export type ReqTunnelsCreate = {
	name: Option<String>;
	tunnel_type: Option<TunnelType>;
	tunnel_description: Option<String>;
	port_type: PortType;
	port_count: u16;
	origin: TunnelOriginCreate;
	enabled: bool;
	alloc: Option<TunnelCreateUseAllocation>;
	firewall_id: Option<Uuid>;
	proxy_protocol: Option<ProxyProtocol>;
};

export type TunnelOriginCreate = { type: "default", data: AssignedDefaultCreate }
	| { type: "agent", data: AssignedAgentCreate }
	| { type: "managed", data: AssignedManagedCreate };

export type AssignedDefaultCreate = {
	local_ip: IpAddr;
	local_port: Option<u16>;
};

export type AssignedAgentCreate = {
	agent_id: Uuid;
	local_ip: IpAddr;
	local_port: Option<u16>;
};

export type AssignedManagedCreate = {
	agent_id: Option<Uuid>;
};

export type TunnelCreateUseAllocation = { type: "dedicated-ip", details: UseAllocDedicatedIp }
	| { type: "port-allocation", details: UseAllocPortAlloc }
	| { type: "region", details: UseRegion };

export type UseAllocPortAlloc = {
	alloc_id: Uuid;
};

export type UseRegion = {
	region: PlayitNetwork;
};

export type ProxyProtocol = "proxy-protocol-v1"
	| "proxy-protocol-v2";

export type TunnelCreateError = "DefaultAgentNotSupported"
	| "AgentNotFound"
	| "InvalidAgentId"
	| "AgentVersionTooOld"
	| "DedicatedIpNotFound"
	| "DedicatedIpPortNotAvailable"
	| "DedicatedIpNotEnoughSpace"
	| "PortAllocNotFound"
	| "InvalidIpHostname"
	| "ManagedMissingAgentId"
	| "InvalidPortCount"
	| "RequiresVerifiedAccount"
	| "FirewallNotFound"
	| "AllocInvalid"
	| "InvalidOrigin"
	| "RequiresPlayitPremium"
	| "TunnelTypeBlockedOnRegion"
	| "TunnelTypeRequiresDescription"
	| "AccountHasFlaggedTunnel"
	| "AccountTunnelLimitReached"
	| "AccountUnassignedTunnelLimitReached"
	| "Other";

export type ReqTunnelsList = {
	tunnel_id: Option<Uuid>;
	agent_id: Option<Uuid>;
};

export type AccountTunnels = {
	tunnels: Vec<AccountTunnel>;
	tcp_alloc: AllocatedPorts;
	udp_alloc: AllocatedPorts;
};

export type AccountTunnel = {
	id: Uuid;
	tunnel_type: Option<TunnelType>;
	created_at: DateTimeUtc;
	name: Option<String>;
	port_type: PortType;
	port_count: u16;
	alloc: AccountTunnelAllocation;
	origin: Option<TunnelOrigin>;
	domain: Option<TunnelDomain>;
	firewall_id: Option<Uuid>;
	ratelimit: Ratelimit;
	active: bool;
	disabled_reason: Option<TunnelOfflineReason>;
	region: Option<PlayitNetwork>;
	expire_notice: Option<ExpireNotice>;
	proxy_protocol: Option<ProxyProtocol>;
	hostname_verify_level: HostnameVerifyLevel;
	agent_over_limit: bool;
	nethernet_token?: Option<String>;
	playit_cve_detect_action?: Option<CveDetectAction>;
	playit_cve_detect_threshold?: Option<CveDetectCertainty>;
};

export type AccountTunnelAllocation = { status: "pending", data: null }
	| { status: "disabled", data: TunnelDisabled }
	| { status: "allocated", data: TunnelAllocated };

export type TunnelDisabled = {
	reason: TunnelOfflineReason;
};

export type TunnelOfflineReason = "requires-premium"
	| "over-port-limit"
	| "ip-used-in-gre"
	| "public-port-not-available"
	| "firewall-requires-premium"
	| "firewall-over-limit"
	| "cve-discovery-unresolved";

export type TunnelAllocated = {
	id: Uuid;
	ip_hostname: String;
	static_ip4: Option<Ipv4Addr>;
	static_ip6: Ipv6Addr;
	assigned_domain: String;
	assigned_srv: Option<String>;
	tunnel_ip: IpAddr;
	port_start: u16;
	port_end: u16;
	assignment: TunnelAssignment;
	ip_type: IpType;
	region: PlayitNetwork;
};

export type TunnelAssignment = { type: "dedicated-ip", subscription: TunnelDedicatedIp }
	| { type: "shared-ip", subscription: null }
	| { type: "dedicated-port", subscription: SubscriptionId };

export type TunnelDedicatedIp = {
	sub_id: Uuid;
	region: PlayitNetwork;
};

export type SubscriptionId = {
	sub_id: Uuid;
};

export type IpType = "both"
	| "ip4"
	| "ip6";

export type TunnelOrigin = { type: "agent", data: AssignedAgent }
	| { type: "managed", data: AssignedManaged };

export type AssignedAgent = {
	agent_id: Uuid;
	agent_name: String;
	local_ip: IpAddr;
	local_port: Option<u16>;
};

export type AssignedManaged = {
	agent_id: Uuid;
	agent_name: String;
};

export type TunnelDomain = {
	id: Uuid;
	name: String;
};

export type Ratelimit = {
	bytes_per_second: Option<u32>;
	packets_per_second: Option<u32>;
};

export type AllocatedPorts = {
	allowed: u32;
	claimed: u32;
	desired: u32;
};

export type ReqTunnelsUpdate = {
	tunnel_id: Uuid;
	local_ip: IpAddr;
	local_port: Option<u16>;
	agent_id: Option<Uuid>;
	enabled: bool;
};

export type UpdateError = "ChangingAgentIdNotAllowed"
	| "TunnelNotFound"
	| "CannotUpdateLocalAddressForUnassignedTunnel"
	| "InvalidAgentId"
	| "AddressOrProxyProtoNotSupportedByAgent"
	| "AgentDoesNotAllowTunnelType"
	| "FieldNotEditable"
	| "AgentTunnelTypeNotFound"
	| "AgentVersionNeedsNewRelease";

export type ReqTunnelsDelete = {
	tunnel_id: Uuid;
};

export type DeleteError = "TunnelNotFound";

export type ReqTunnelsRename = {
	tunnel_id: Uuid;
	name: String;
};

export type TunnelRenameError = "TunnelNotFound";

export type ReqTunnelsFirewallAssign = {
	tunnel_id: Uuid;
	firewall_id: Option<Uuid>;
};

export type TunnelsFirewallAssignError = "TunnelNotFound"
	| "InvalidFirewallId";

export type ReqTunnelsRatelimit = {
	tunnel_id: Uuid;
	bytes_per_second: Option<u32>;
	packets_per_second: Option<u32>;
};

export type TunnelRatelimitError = "TunnelNotFound"
	| "InvalidRatelimit"
	| "PlayitPremiumRequired";

export type ReqTunnelsEnable = {
	tunnel_id: Uuid;
	enabled: bool;
};

export type TunnelEnableError = "TunnelNotFound";

export type ReqTunnelsCveList = {
	tunnel_id?: Option<Uuid>;
};

export type TunnelCveDiscoveries = {
	discoveries: Vec<TunnelCveDiscovery>;
};

export type TunnelCveDiscovery = {
	id: Uuid;
	tunnel_id: Uuid;
	created_at: DateTimeUtc;
	updated_at: DateTimeUtc;
	resolved_at: Option<DateTimeUtc>;
	finding: String;
	details: String;
	certainty: CveDetectCertainty;
	action: CveDetectAction;
};

export type ReqTunnelsCveResolve = {
	discovery_id: Uuid;
};

export type TunnelCveResolveError = "DiscoveryNotFound";

export type ReqClaimSetup = {
	code: String;
	agent_type: ClaimAgentType;
	version: String;
};

export type ClaimAgentType = "assignable"
	| "self-managed";

export type ClaimSetupResponse = "WaitingForUserVisit"
	| "WaitingForUser"
	| "UserAccepted"
	| "UserRejected";

export type ClaimSetupError = "CodeExpired";

export type ReqClaimExchange = {
	code: String;
};

export type AgentSecretKey = {
	secret_key: String;
};

export type ClaimExchangeError = "CodeNotFound"
	| "CodeExpired"
	| "UserRejected"
	| "NotAccepted"
	| "NotSetup";

export type ReqAgentsRename = {
	agent_id: Uuid;
	name: String;
};

export type AgentRenameError = "AgentNotFound"
	| "InvalidAgentId";

export type ReqAgentsRoutingSet = {
	agent_id: Uuid;
	routing: AgentRoutingTarget;
	disable_ip6?: bool;
};

export type AgentRoutingTarget = { type: "Automatic", details: null }
	| { type: "Pop", details: PlayitPop }
	| { type: "Region", details: PlayitNetwork };

export type AgentRoutingSetError = "RequiresPremium"
	| "AgentNotFound"
	| "InvalidAgentId"
	| "RegionNotSupported";

export type ReqAgentsRoutingGet = {
	agent_id: Option<Uuid>;
};

export type AgentRouting = {
	agent_id: Uuid;
	targets4: Vec<Ipv4Addr>;
	targets6: Vec<Ipv6Addr>;
	disable_ip6: bool;
};

export type AgentRoutingGetError = "MissingAgentId"
	| "InvalidAgentId";

export type ReqAgentsRundata = object;

export type AgentRunData = {
	agent_id: Uuid;
	agent_type: AgentType;
	account_status: AgentAccountStatus;
	tunnels: Vec<AgentTunnel>;
	pending: Vec<AgentPendingTunnel>;
	account_features: AccountFeatures;
};

export type AgentType = "default"
	| "assignable"
	| "self-managed";

export type AgentAccountStatus = "account-delete-scheduled"
	| "banned"
	| "has-message"
	| "email-not-verified"
	| "guest"
	| "ready"
	| "agent-over-limit"
	| "agent-disabled";

export type AgentTunnel = {
	id: Uuid;
	internal_id: u64;
	name: Option<String>;
	ip_num: u64;
	region_num: u16;
	port: PortRange;
	proto: PortType;
	local_ip: IpAddr;
	local_port: u16;
	tunnel_type: Option<String>;
	assigned_domain: String;
	custom_domain: Option<String>;
	disabled: Option<AgentTunnelDisabled>;
	proxy_protocol: Option<ProxyProtocol>;
	agent_config: AgentTunnelConfig;
};

export type PortRange = {
	from: u16;
	to: u16;
};

export type AgentTunnelDisabled = "ByUser"
	| "BySystem";

export type AgentPendingTunnel = {
	id: Uuid;
	name: Option<String>;
	proto: PortType;
	port_count: u16;
	tunnel_type: Option<String>;
	is_disabled: bool;
	region_num: u16;
};

export type AccountFeatures = {
	regional_tunnels: bool;
};

export type ReqDomainsList = object;

export type Domains = {
	domains: Vec<Domain>;
	external_name_servers: Vec<String>;
};

export type Domain = {
	id: Uuid;
	name: String;
	external_method: Option<ExternalDomainMethod>;
	parent: Option<Uuid>;
	sub_id: Uuid;
	ip_version_only: Option<IpVersion>;
	target: Option<DomainTarget>;
	external_check_error: Option<ExternalDomainCheckError>;
	external_failing_since: Option<DateTimeUtc>;
	external_cname_target: Option<String>;
	removable_at?: Option<DateTimeUtc>;
};

export type ExternalDomainMethod = "Ns"
	| "Cname";

export type IpVersion = "ipv4"
	| "ipv6";

export type DomainTarget = { type: "ip-address", details: DomainTargetIp }
	| { type: "tunnel", details: DomainTargetTunnel }
	| { type: "external-cname", details: DomainTargetExternalCName }
	| { type: "gateway", details: DomainTargetGateway };

export type DomainTargetIp = {
	ip_address: IpAddr;
};

export type DomainTargetTunnel = {
	tunnel_id: Uuid;
};

export type DomainTargetExternalCName = {
	cname: String;
};

export type DomainTargetGateway = {
	gateway_id: Uuid;
};

export type ExternalDomainCheckError = "dns-lookup-failed"
	| "ns-records-missing"
	| "ns-records-mismatch"
	| "cname-record-missing"
	| "cname-target-invalid"
	| "gateway-not-assigned"
	| "domain-taken"
	| "parent-domain-taken"
	| "sub-domain-taken";

export type ReqShopPrices = object;

export type ShopPrices = {
	currency_guess: Option<Currency>;
	prices: Vec<ShopPrice>;
};

export type Currency = "USD"
	| "EUR"
	| "GBP"
	| "BRL"
	| "AUD"
	| "INR";

export type ShopPrice = {
	product: SubProductType;
	currency: Currency;
	monthly: Option<u32>;
	yearly: Option<u32>;
};

export type SubProductType = "playit-premium"
	| "playit-premium-trial"
	| "dedicated-ip"
	| "udp-ports"
	| "tcp-ports"
	| "both-ports"
	| "custom-domain"
	| "dedicated-port-alloc";

export type ReqShopAvailabilityCustomDomain = {
	name: String;
};

export type IsAvailable = {
	is_available: bool;
};

export type ReqProtoRegister = {
	agent_version?: Option<PlayitAgentVersion>;
	proto_version?: u64;
	version?: AgentVersion;
	platform?: Platform;
	client_addr: SocketAddr;
	tunnel_addr: SocketAddr;
};

export type PlayitAgentVersion = {
	version: AgentVersionOld;
	proto_version?: u64;
};

export type AgentVersionOld = {
	platform: Platform;
	version: String;
	has_expired?: bool;
};

export type Platform = "linux"
	| "freebsd"
	| "windows"
	| "macos"
	| "android"
	| "ios"
	| "docker"
	| "minecraft-plugin"
	| "unknown";

export type AgentVersion = {
	variant_id: Uuid;
	version_major: u32;
	version_minor: u32;
	version_patch: u32;
};

export type SocketAddr = string;

export type SignedAgentKey = {
	key: String;
};

export type ProtoRegisterError = "UnknownPlayitVersion"
	| "DisabledByUser"
	| "AgentDisabledOverLimit"
	| "AccountBanned";

export type ReqChargeGet = {
	reference_code: String;
};

export type ChargeDetails = {
	reference_code: String;
	created_at: DateTimeUtc;
	invoice_type: InvoiceType;
	invoice_status: InvoiceStatus;
	total_cost: String;
	items: Vec<ChargeDetailsItem>;
	refund: Option<RefundStatus>;
	currency: Currency;
};

export type InvoiceType = "Subscription"
	| "StartSubscription"
	| "StripeSubscription";

export type InvoiceStatus = "draft"
	| "open"
	| "paid"
	| "void"
	| "uncollectible";

export type ChargeDetailsItem = {
	product: SubProductType;
	months: u32;
	total_cost: String;
};

export type RefundStatus = { type: "Pending", details: PendingRefundRequest }
	| { type: "Applied", details: RefundApplied }
	| { type: "DisputeCreated", details: DisputeCreated }
	| { type: "ChargedBack", details: ChargedBack };

export type PendingRefundRequest = {
	created_at: DateTimeUtc;
	reason: RefundRequestReason;
};

export type RefundRequestReason = "fraud"
	| "not-satisfied"
	| "issuer-fraud-warning";

export type RefundApplied = {
	created_at: DateTimeUtc;
	refund_amount: String;
};

export type DisputeCreated = {
	created_at: DateTimeUtc;
};

export type ChargedBack = {
	created_at: DateTimeUtc;
	amount: String;
};

export type ChargeGetError = "ChargeNotFound";

export type ReqChargeRefund = {
	reference_code: String;
	reason: RefundRequestReason;
	email: Option<String>;
	refund_message: Option<String>;
};

export type ChargeRefundError = "ChargeNotFound"
	| "UnauthorizedReason";

export type ReqProtoMtuSubmit = {
	measurements: Vec<AgentMtuMeasurement>;
};

export type AgentMtuMeasurement = {
	data_center_id: u32;
	direction: AgentMtuDirection;
	mtu: u16;
};

export type AgentMtuDirection = "send"
	| "receive";

export type ProtoMtuSubmit = {
	accepted: u64;
};

export type ProtoMtuSubmitError = "EmptyMeasurements"
	| "TooManyMeasurements"
	| "InvalidMtu"
	| "InvalidDataCenter";

export type ReqQueryRegion = {
	limit_region: Option<PlayitNetwork>;
};

export type QueryRegion = {
	region: PlayitNetwork;
	pop: PlayitPop;
};

export type QueryRegionError = "FailedToDetermineLocation";

export type ReqHealth = object;

export type HealthResponse = {
	database: bool;
};

export type ReqStatusPage = object;

export type StatusPage = {
	generated_at: Option<DateTimeUtc>;
	categories: Vec<StatusPageCategory>;
};

export type StatusPageCategory = {
	category: String;
	elements: Vec<StatusPageEntry>;
};

export type StatusPageEntry = {
	id: u64;
	title: String;
	details: String;
	status: String;
	status_level: StatusLevel;
	updated_at: DateTimeUtc;
};

export type StatusLevel = "success"
	| "warning"
	| "error"
	| "info"
	| "critical";

