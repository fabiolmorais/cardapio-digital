package br.com.cardapio.config;

import br.com.cardapio.application.port.in.delivery.GetDeliveryOrderUseCase;
import br.com.cardapio.application.port.in.delivery.GetStorefrontUseCase;
import br.com.cardapio.application.port.in.delivery.IdentifyCustomerUseCase;
import br.com.cardapio.application.port.in.delivery.PlaceDeliveryOrderUseCase;
import br.com.cardapio.application.port.out.customer.CustomerPort;
import br.com.cardapio.application.port.out.customer.CustomerSessionPort;
import br.com.cardapio.application.port.out.customer.PhoneVerificationPort;
import br.com.cardapio.application.port.out.billing.DeliveryBillingPort;
import br.com.cardapio.application.service.billing.DeliveryBillingService;
import br.com.cardapio.application.port.out.delivery.DeliveryOrderPort;
import br.com.cardapio.application.port.out.delivery.StorefrontPort;
import br.com.cardapio.application.port.in.delivery.ConfirmPhoneByWhatsAppUseCase;
import br.com.cardapio.application.port.in.delivery.NotifyDeliveryCustomerUseCase;
import br.com.cardapio.application.port.in.whatsapp.ManageWhatsAppUseCase;
import br.com.cardapio.application.port.in.whatsapp.ReceiveWhatsAppUseCase;
import br.com.cardapio.application.port.out.whatsapp.CustomerLinkPort;
import br.com.cardapio.application.port.out.whatsapp.WhatsAppAccountPort;
import br.com.cardapio.application.port.out.whatsapp.WhatsAppConfirmationPort;
import br.com.cardapio.application.port.out.whatsapp.WhatsAppConversationPort;
import br.com.cardapio.application.service.delivery.ConfirmPhoneByWhatsAppService;
import br.com.cardapio.application.service.delivery.NotifyDeliveryCustomerService;
import br.com.cardapio.application.service.whatsapp.ManageWhatsAppService;
import br.com.cardapio.application.service.whatsapp.ReceiveWhatsAppService;
import br.com.cardapio.application.port.out.messaging.MessagingPort;
import br.com.cardapio.application.service.delivery.GetDeliveryOrderService;
import br.com.cardapio.application.service.delivery.GetStorefrontService;
import br.com.cardapio.application.service.delivery.IdentifyCustomerService;
import br.com.cardapio.application.service.delivery.ManageDeliveryOrdersService;
import br.com.cardapio.application.service.delivery.PlaceDeliveryOrderService;
import br.com.cardapio.application.port.in.delivery.GetDeliverySettingsUseCase;
import br.com.cardapio.application.port.in.delivery.UpdateDeliverySettingsUseCase;
import br.com.cardapio.application.port.out.delivery.DeliveryPlacesPort;
import br.com.cardapio.application.port.out.delivery.DeliverySettingsPort;
import br.com.cardapio.application.port.out.delivery.DeliveryTripPort;
import br.com.cardapio.application.port.out.account.LoadMembershipPort;
import br.com.cardapio.application.port.in.delivery.CourierDeliveriesUseCase;
import br.com.cardapio.application.service.delivery.CourierDeliveriesService;
import br.com.cardapio.application.service.delivery.GetDeliverySettingsService;
import br.com.cardapio.application.service.delivery.UpdateDeliverySettingsService;
import br.com.cardapio.application.port.in.delivery.CustomerAddressesUseCase;
import br.com.cardapio.application.port.in.delivery.ForgetExpiredPinsUseCase;
import br.com.cardapio.application.port.in.delivery.ManageDeliveryAreaUseCase;
import br.com.cardapio.application.port.out.customer.CustomerAddressPort;
import br.com.cardapio.application.port.out.delivery.DeliveryAreaPort;
import br.com.cardapio.application.port.out.geo.GeocodingPort;
import br.com.cardapio.application.port.out.geo.PostalCodePort;
import br.com.cardapio.application.port.out.geo.RoutingPort;
import br.com.cardapio.application.service.delivery.CustomerAddressesService;
import br.com.cardapio.application.service.delivery.ForgetExpiredPinsService;
import br.com.cardapio.application.service.delivery.ManageDeliveryAreaService;
import br.com.cardapio.application.port.in.rating.ManageRatingsUseCase;
import br.com.cardapio.application.port.in.rating.RateServiceUseCase;
import br.com.cardapio.application.port.out.rating.RatingPort;
import br.com.cardapio.application.service.rating.ManageRatingsService;
import br.com.cardapio.application.service.rating.RateServiceService;
import br.com.cardapio.application.port.in.menu.PurgeMenuEventsUseCase;
import br.com.cardapio.application.port.in.menu.RecordMenuEventsUseCase;
import br.com.cardapio.application.port.out.menu.MenuEventPort;
import br.com.cardapio.application.service.menu.PurgeMenuEventsService;
import br.com.cardapio.application.service.menu.RecordMenuEventsService;
import br.com.cardapio.application.port.in.report.AuthorizeReportExportUseCase;
import br.com.cardapio.application.port.in.report.ManageReportAlertsUseCase;
import br.com.cardapio.application.port.in.report.ManageRevenueGoalsUseCase;
import br.com.cardapio.application.port.in.report.SendReportAlertsUseCase;
import br.com.cardapio.application.port.in.report.GetPhoneRodizioReportUseCase;
import br.com.cardapio.application.port.in.report.GetTableReportUseCase;
import br.com.cardapio.application.port.in.report.GetTeamReportUseCase;
import br.com.cardapio.application.port.out.report.PhoneRodizioReportPort;
import br.com.cardapio.application.port.out.report.ReportAlertPort;
import br.com.cardapio.application.port.out.report.RevenueGoalPort;
import br.com.cardapio.application.port.out.report.TableReportPort;
import br.com.cardapio.application.port.out.report.RatingReportPort;
import br.com.cardapio.application.port.out.report.TeamReportPort;
import br.com.cardapio.application.service.report.AuthorizeReportExportService;
import br.com.cardapio.application.service.report.ManageReportAlertsService;
import br.com.cardapio.application.service.report.ManageRevenueGoalsService;
import br.com.cardapio.application.service.report.SendReportAlertsService;
import br.com.cardapio.application.service.report.GetPhoneRodizioReportService;
import br.com.cardapio.application.service.report.GetTableReportService;
import br.com.cardapio.application.service.report.GetTeamReportService;
import br.com.cardapio.application.port.out.report.OperationReportPort;
import br.com.cardapio.application.port.out.device.StaffShiftPort;
import br.com.cardapio.application.port.out.menu.ProductStatusHistoryPort;
import br.com.cardapio.application.port.out.rodizio.RodizioCardHistoryPort;
import br.com.cardapio.application.port.out.order.DuplicateWarningPort;
import br.com.cardapio.application.port.out.order.TabPeoplePort;
import br.com.cardapio.application.port.in.order.TabPeopleUseCase;
import br.com.cardapio.application.service.order.TabPeopleService;
import br.com.cardapio.application.port.in.device.CloseExpiredShiftsUseCase;
import br.com.cardapio.application.service.device.CloseExpiredShiftsService;
import br.com.cardapio.application.port.in.unit.ManageUnitsUseCase;
import br.com.cardapio.application.port.in.account.*;
import br.com.cardapio.application.port.in.account.RequestPasswordResetUseCase;
import br.com.cardapio.application.port.in.account.ResetPasswordUseCase;
import br.com.cardapio.application.port.in.brand.GetBrandUseCase;
import br.com.cardapio.application.port.in.brand.RemoveLogoUseCase;
import br.com.cardapio.application.port.in.brand.SetLogoUseCase;
import br.com.cardapio.application.port.in.brand.StartLogoUploadUseCase;
import br.com.cardapio.application.port.in.brand.UpdateBrandUseCase;
import br.com.cardapio.application.port.in.call.AcceptCallUseCase;
import br.com.cardapio.application.port.in.call.ReleaseCallUseCase;
import br.com.cardapio.application.port.in.call.BlockCallerUseCase;
import br.com.cardapio.application.port.in.call.CancelCallUseCase;
import br.com.cardapio.application.port.in.call.DeclineCallUseCase;
import br.com.cardapio.application.port.in.call.FinishCallUseCase;
import br.com.cardapio.application.port.in.call.ListCallQueueUseCase;
import br.com.cardapio.application.port.in.call.ListTableCallsUseCase;
import br.com.cardapio.application.port.in.call.ListTvCallQueueUseCase;
import br.com.cardapio.application.port.in.call.RequestCallUseCase;
import br.com.cardapio.application.port.in.device.ClaimPairingUseCase;
import br.com.cardapio.application.port.in.device.CurrentDeviceUseCase;
import br.com.cardapio.application.port.in.device.ListCourierDevicesUseCase;
import br.com.cardapio.application.port.in.device.InviteDeviceUseCase;
import br.com.cardapio.application.port.in.device.LinkDeviceUseCase;
import br.com.cardapio.application.port.in.device.ListDevicesUseCase;
import br.com.cardapio.application.port.in.device.StartPairingUseCase;
import br.com.cardapio.application.port.in.device.UnlinkDeviceUseCase;
import br.com.cardapio.application.port.in.floor.ActivateSectorUseCase;
import br.com.cardapio.application.port.in.floor.CreateSectorUseCase;
import br.com.cardapio.application.port.in.floor.CreateTableUseCase;
import br.com.cardapio.application.port.in.floor.DeactivateSectorUseCase;
import br.com.cardapio.application.port.in.floor.ListSectorsUseCase;
import br.com.cardapio.application.port.in.floor.ListTablesUseCase;
import br.com.cardapio.application.port.in.floor.RenameSectorUseCase;
import br.com.cardapio.application.port.in.floor.RotateTableTokenUseCase;
import br.com.cardapio.application.port.in.floor.UpdateTableUseCase;
import br.com.cardapio.application.port.in.floor.ViewPublicTableUseCase;
import br.com.cardapio.application.port.in.menu.*;
import br.com.cardapio.application.port.in.menu.AddProductMediaUseCase;
import br.com.cardapio.application.port.in.menu.GetPublicMenuUseCase;
import br.com.cardapio.application.port.in.menu.ListProductMediaUseCase;
import br.com.cardapio.application.port.in.menu.RemoveProductMediaUseCase;
import br.com.cardapio.application.port.in.menu.ReorderProductMediaUseCase;
import br.com.cardapio.application.port.in.menu.StartMediaUploadUseCase;
import br.com.cardapio.application.port.in.menu.StartVideoUploadUseCase;
import br.com.cardapio.application.port.in.menu.SyncVideoUseCase;
import br.com.cardapio.application.port.in.order.AdvanceOrderItemUseCase;
import br.com.cardapio.application.port.in.order.CancelOrderItemByStaffUseCase;
import br.com.cardapio.application.port.in.order.CancelOrderItemUseCase;
import br.com.cardapio.application.port.in.order.CloseTabUseCase;
import br.com.cardapio.application.port.in.order.GetOrderSettingsUseCase;
import br.com.cardapio.application.port.in.order.GetTabUseCase;
import br.com.cardapio.application.port.in.live.GetLiveFloorUseCase;
import br.com.cardapio.application.port.in.live.GetTvBoardUseCase;
import br.com.cardapio.application.port.out.live.LiveFloorPort;
import br.com.cardapio.application.service.live.GetLiveFloorService;
import br.com.cardapio.application.service.live.GetTvBoardService;
import br.com.cardapio.application.port.in.order.ListClosedTabsUseCase;
import br.com.cardapio.application.port.in.order.ReceiveBillPaymentUseCase;
import br.com.cardapio.application.port.in.order.ListKitchenQueueUseCase;
import br.com.cardapio.application.port.in.order.ListPrintJobsUseCase;
import br.com.cardapio.application.port.in.order.ClaimPrintJobUseCase;
import br.com.cardapio.application.port.out.order.KitchenPrintPort;
import br.com.cardapio.application.port.in.order.ListOpenTabsUseCase;
import br.com.cardapio.application.port.in.order.ListTableOrdersUseCase;
import br.com.cardapio.application.port.in.order.ListWaitingOrdersUseCase;
import br.com.cardapio.application.port.in.menu.GetStaffMenuUseCase;
import br.com.cardapio.application.port.in.order.GetStaffOrderSheetUseCase;
import br.com.cardapio.application.port.in.order.ManageCounterTabsUseCase;
import br.com.cardapio.application.port.in.order.PlaceOrderUseCase;
import br.com.cardapio.application.port.in.order.PlaceStaffOrderUseCase;
import br.com.cardapio.application.port.in.order.ReviewOrderUseCase;
import br.com.cardapio.application.port.in.order.UpdateOrderSettingsUseCase;
import br.com.cardapio.application.port.in.plan.GetSubscriptionUseCase;
import br.com.cardapio.application.port.in.report.GetReportContextUseCase;
import br.com.cardapio.application.port.in.report.GetUnitComparisonUseCase;
import br.com.cardapio.application.port.in.report.RefreshReportSummaryUseCase;
import br.com.cardapio.application.port.out.report.ReportSummaryPort;
import br.com.cardapio.application.port.in.report.GetOverviewReportUseCase;
import br.com.cardapio.application.port.in.report.GetMenuReportUseCase;
import br.com.cardapio.application.port.out.report.MenuInterestReportPort;
import br.com.cardapio.application.port.out.report.MenuReportPort;
import br.com.cardapio.application.service.report.GetMenuReportService;
import br.com.cardapio.application.port.in.report.GetKitchenReportUseCase;
import br.com.cardapio.application.port.out.report.KitchenReportPort;
import br.com.cardapio.application.service.report.GetKitchenReportService;
import br.com.cardapio.application.port.in.report.ManageDailySummaryUseCase;
import br.com.cardapio.application.port.in.report.SendDailySummariesUseCase;
import br.com.cardapio.application.port.out.report.DailySummaryPort;
import br.com.cardapio.application.service.report.ManageDailySummaryService;
import br.com.cardapio.application.service.report.SendDailySummariesService;
import br.com.cardapio.application.port.in.report.GetSalesReportUseCase;
import br.com.cardapio.application.port.out.report.SalesReportPort;
import br.com.cardapio.application.service.report.GetOverviewReportService;
import br.com.cardapio.application.service.report.GetSalesReportService;
import br.com.cardapio.application.port.out.report.ReportActivityPort;
import br.com.cardapio.application.service.report.GetReportContextService;
import br.com.cardapio.application.service.report.GetUnitComparisonService;
import br.com.cardapio.application.service.report.RefreshReportSummaryService;
import br.com.cardapio.application.port.in.plan.ListPlansUseCase;
import br.com.cardapio.application.port.in.plan.RequestPlanUseCase;
import br.com.cardapio.application.port.in.plan.SendTrialNoticesUseCase;
import br.com.cardapio.application.port.in.presence.CheckPresenceUseCase;
import br.com.cardapio.application.port.in.presence.GetPresenceRuleUseCase;
import br.com.cardapio.application.port.in.presence.UpdatePresenceRuleUseCase;
import br.com.cardapio.application.port.in.push.ManagePushUseCase;
import br.com.cardapio.application.port.in.push.NotifyStaffUseCase;
import br.com.cardapio.application.port.in.realtime.WatchStaffEventsUseCase;
import br.com.cardapio.application.port.in.realtime.WatchTableEventsUseCase;
import br.com.cardapio.application.port.in.realtime.WatchTvEventsUseCase;
import br.com.cardapio.application.port.in.rodizio.ActivateRodizioUseCase;
import br.com.cardapio.application.port.in.rodizio.ChangeRodizioGuestsUseCase;
import br.com.cardapio.application.port.in.rodizio.JoinRodizioUseCase;
import br.com.cardapio.application.port.in.rodizio.RodizioBannerUseCase;
import br.com.cardapio.application.port.in.rodizio.ListPassagemRequestsUseCase;
import br.com.cardapio.application.port.in.rodizio.ListPassagemTablesUseCase;
import br.com.cardapio.application.port.in.rodizio.ListRodiziosUseCase;
import br.com.cardapio.application.port.in.rodizio.ManageRodiziosUseCase;
import br.com.cardapio.application.port.in.rodizio.QuoteRodiziosUseCase;
import br.com.cardapio.application.port.in.rodizio.TurnRodizioCardUseCase;
import br.com.cardapio.application.port.in.tablesession.EndExpiredSessionsUseCase;
import br.com.cardapio.application.port.in.tablesession.StartTableSessionUseCase;
import br.com.cardapio.application.port.in.team.AddTeamMemberUseCase;
import br.com.cardapio.application.port.in.team.DeactivateTeamMemberUseCase;
import br.com.cardapio.application.port.in.team.ListPinMembersUseCase;
import br.com.cardapio.application.port.in.team.ListTeamUseCase;
import br.com.cardapio.application.port.in.team.ReactivateTeamMemberUseCase;
import br.com.cardapio.application.port.in.team.UpdateTeamMemberUseCase;
import br.com.cardapio.application.port.out.account.*;
import br.com.cardapio.application.port.out.account.EstablishmentTimeZonePort;
import br.com.cardapio.application.port.out.account.PasswordResetPort;
import br.com.cardapio.application.port.out.brand.BrandPort;
import br.com.cardapio.application.port.out.call.CallPort;
import br.com.cardapio.application.port.out.device.DevicePairingPort;
import br.com.cardapio.application.port.out.device.DevicePort;
import br.com.cardapio.application.port.out.device.DeviceSessionPort;
import br.com.cardapio.application.port.out.email.EmailSenderPort;
import br.com.cardapio.application.port.out.floor.DiningTablePort;
import br.com.cardapio.application.port.out.floor.TableActivityPort;
import br.com.cardapio.application.port.out.floor.SectorPort;
import br.com.cardapio.application.port.out.floor.TableDisplayRenderer;
import br.com.cardapio.application.port.out.media.ImageProcessorPort;
import br.com.cardapio.application.port.out.media.MediaStoragePort;
import br.com.cardapio.application.port.out.menu.MenuCategoryPort;
import br.com.cardapio.application.port.out.menu.PopularProductsPort;
import br.com.cardapio.application.port.out.menu.ProductMediaPort;
import br.com.cardapio.application.port.out.menu.OptionGroupPort;
import br.com.cardapio.application.port.out.menu.ProductOptionsPort;
import br.com.cardapio.application.port.out.menu.ProductPort;
import br.com.cardapio.application.port.out.order.OrderPort;
import br.com.cardapio.application.port.out.order.OrderSettingsPort;
import br.com.cardapio.application.port.out.order.TabPaymentPort;
import br.com.cardapio.application.port.out.order.TabPort;
import br.com.cardapio.application.port.out.plan.LoadPlansPort;
import br.com.cardapio.application.port.out.plan.SubscriptionPort;
import br.com.cardapio.application.port.out.plan.TrialNoticePort;
import br.com.cardapio.application.port.out.presence.PresenceRulePort;
import br.com.cardapio.application.port.out.push.PushSenderPort;
import br.com.cardapio.application.port.out.push.PushSubscriptionPort;
import br.com.cardapio.application.port.out.realtime.EventPublisherPort;
import br.com.cardapio.application.port.out.realtime.EventStreamPort;
import br.com.cardapio.application.port.out.rodizio.RodizioPort;
import br.com.cardapio.application.port.out.rodizio.RodizioPhonePort;
import br.com.cardapio.application.port.out.rodizio.TabRodizioPort;
import br.com.cardapio.application.port.out.security.AccessTokenIssuer;
import br.com.cardapio.application.port.out.security.PasswordHasher;
import br.com.cardapio.application.port.out.security.RandomCodeGenerator;
import br.com.cardapio.application.port.out.security.RandomTokenGenerator;
import br.com.cardapio.application.port.out.tablesession.TableSessionPort;
import br.com.cardapio.application.port.out.team.TeamMemberPort;
import br.com.cardapio.application.port.out.video.VideoHostingPort;
import br.com.cardapio.application.service.unit.ManageUnitsService;
import br.com.cardapio.application.service.account.*;
import br.com.cardapio.application.service.account.RequestPasswordResetService;
import br.com.cardapio.application.service.account.ResetPasswordService;
import br.com.cardapio.application.service.brand.GetBrandService;
import br.com.cardapio.application.service.brand.RemoveLogoService;
import br.com.cardapio.application.service.brand.SetLogoService;
import br.com.cardapio.application.service.brand.StartLogoUploadService;
import br.com.cardapio.application.service.brand.UpdateBrandService;
import br.com.cardapio.application.service.call.AcceptCallService;
import br.com.cardapio.application.service.call.BlockCallerService;
import br.com.cardapio.application.service.call.CancelCallService;
import br.com.cardapio.application.service.call.DeclineCallService;
import br.com.cardapio.application.service.call.FinishCallService;
import br.com.cardapio.application.service.call.ReleaseCallService;
import br.com.cardapio.application.service.call.ListCallQueueService;
import br.com.cardapio.application.service.call.ListTableCallsService;
import br.com.cardapio.application.service.call.ListTvCallQueueService;
import br.com.cardapio.application.service.call.RequestCallService;
import br.com.cardapio.application.service.device.ClaimPairingService;
import br.com.cardapio.application.service.device.CurrentDeviceService;
import br.com.cardapio.application.service.device.ListCourierDevicesService;
import br.com.cardapio.application.service.device.DeviceAuthenticator;
import br.com.cardapio.application.service.device.InviteDeviceService;
import br.com.cardapio.application.service.device.LinkDeviceService;
import br.com.cardapio.application.service.device.ListDevicesService;
import br.com.cardapio.application.service.device.StartPairingService;
import br.com.cardapio.application.service.device.UnlinkDeviceService;
import br.com.cardapio.application.service.floor.ActivateSectorService;
import br.com.cardapio.application.service.floor.CreateSectorService;
import br.com.cardapio.application.service.floor.CreateTableService;
import br.com.cardapio.application.service.floor.DeactivateSectorService;
import br.com.cardapio.application.service.floor.ListSectorsService;
import br.com.cardapio.application.service.floor.ListTablesService;
import br.com.cardapio.application.service.floor.RenameSectorService;
import br.com.cardapio.application.service.floor.RotateTableTokenService;
import br.com.cardapio.application.service.floor.TableDisplayService;
import br.com.cardapio.application.service.floor.UpdateTableService;
import br.com.cardapio.application.service.floor.ViewPublicTableService;
import br.com.cardapio.application.service.menu.*;
import br.com.cardapio.application.service.menu.AddProductMediaService;
import br.com.cardapio.application.service.menu.GetPublicMenuService;
import br.com.cardapio.application.service.menu.PublicMenuBuilder;
import br.com.cardapio.application.service.menu.ListProductMediaService;
import br.com.cardapio.application.service.menu.RemoveProductMediaService;
import br.com.cardapio.application.service.menu.ReorderProductMediaService;
import br.com.cardapio.application.service.menu.StartMediaUploadService;
import br.com.cardapio.application.service.menu.StartVideoUploadService;
import br.com.cardapio.application.service.menu.SyncVideoService;
import br.com.cardapio.application.service.order.AdvanceOrderItemService;
import br.com.cardapio.application.service.order.CancelOrderItemByStaffService;
import br.com.cardapio.application.service.order.CancelOrderItemService;
import br.com.cardapio.application.service.order.CloseTabService;
import br.com.cardapio.application.service.order.GetOrderSettingsService;
import br.com.cardapio.application.service.order.GetTabService;
import br.com.cardapio.application.service.order.ListClosedTabsService;
import br.com.cardapio.application.service.order.ReceiveBillPaymentService;
import br.com.cardapio.application.service.order.ListKitchenQueueService;
import br.com.cardapio.application.service.order.ListPrintJobsService;
import br.com.cardapio.application.service.order.ClaimPrintJobService;
import br.com.cardapio.application.service.order.ListOpenTabsService;
import br.com.cardapio.application.service.order.ListTableOrdersService;
import br.com.cardapio.application.service.order.ListWaitingOrdersService;
import br.com.cardapio.application.service.menu.GetStaffMenuService;
import br.com.cardapio.application.service.order.GetStaffOrderSheetService;
import br.com.cardapio.application.service.order.ManageCounterTabsService;
import br.com.cardapio.application.service.order.PlaceOrderService;
import br.com.cardapio.application.service.order.PlaceStaffOrderService;
import br.com.cardapio.application.service.order.ReviewOrderService;
import br.com.cardapio.application.service.order.UpdateOrderSettingsService;
import br.com.cardapio.application.service.plan.GetSubscriptionService;
import br.com.cardapio.application.service.plan.ListPlansService;
import br.com.cardapio.application.service.plan.RequestPlanService;
import br.com.cardapio.application.service.plan.SendTrialNoticesService;
import br.com.cardapio.application.service.presence.CheckPresenceService;
import br.com.cardapio.application.service.presence.GetPresenceRuleService;
import br.com.cardapio.application.service.presence.UpdatePresenceRuleService;
import br.com.cardapio.application.service.push.ManagePushService;
import br.com.cardapio.application.service.push.NotifyStaffService;
import br.com.cardapio.application.service.realtime.WatchStaffEventsService;
import br.com.cardapio.application.service.realtime.WatchTableEventsService;
import br.com.cardapio.application.service.realtime.WatchTvEventsService;
import br.com.cardapio.application.service.rodizio.ActivateRodizioService;
import br.com.cardapio.application.service.rodizio.ChangeRodizioGuestsService;
import br.com.cardapio.application.service.rodizio.JoinRodizioService;
import br.com.cardapio.application.service.rodizio.RodizioBannerService;
import br.com.cardapio.application.service.rodizio.ListPassagemRequestsService;
import br.com.cardapio.application.service.rodizio.ListPassagemTablesService;
import br.com.cardapio.application.service.rodizio.ListRodiziosService;
import br.com.cardapio.application.service.rodizio.ManageRodiziosService;
import br.com.cardapio.application.service.rodizio.QuoteRodiziosService;
import br.com.cardapio.application.service.rodizio.TurnRodizioCardService;
import br.com.cardapio.application.service.tablesession.BlockedPhonesService;
import br.com.cardapio.application.service.tablesession.EndExpiredSessionsService;
import br.com.cardapio.application.service.tablesession.StartTableSessionService;
import br.com.cardapio.application.service.team.AddTeamMemberService;
import br.com.cardapio.application.service.team.DeactivateTeamMemberService;
import br.com.cardapio.application.service.team.ListPinMembersService;
import br.com.cardapio.application.service.team.ListTeamService;
import br.com.cardapio.application.service.team.ReactivateTeamMemberService;
import br.com.cardapio.application.service.team.UpdateTeamMemberService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;
import br.com.cardapio.application.port.in.order.MoveTabUseCase;
import br.com.cardapio.application.port.out.order.TabMovePort;
import br.com.cardapio.application.service.order.MoveTabService;

/**
 * Registra os casos de uso como beans. Os serviços de aplicação não usam @Service.
 */
@Configuration(proxyBeanMethods = false)
class UseCaseConfig {

    @Bean
    ListPlansUseCase listPlansUseCase(LoadPlansPort loadPlansPort) {
        return new ListPlansService(loadPlansPort);
    }

    @Bean
    SignupUseCase signupUseCase(LoadUserPort loadUserPort, LoadEstablishmentPort loadEstablishmentPort,
                                SaveAccountPort saveAccountPort, PasswordHasher passwordHasher,
                                LoadPlansPort loadPlansPort, SubscriptionPort subscriptionPort, Clock clock) {
        return new SignupService(loadUserPort, loadEstablishmentPort, saveAccountPort, passwordHasher, loadPlansPort,
                subscriptionPort, clock);
    }

    /** Não é caso de uso: é a peça que login e renovação usam para montar a sessão. */
    @Bean
    SessionIssuer sessionIssuer(AccessTokenIssuer accessTokenIssuer, RefreshTokenPort refreshTokenPort,
                                RandomTokenGenerator randomTokenGenerator, Clock clock,
                                @Value("${app.security.refresh-token.ttl}") Duration refreshTokenTtl) {
        return new SessionIssuer(accessTokenIssuer, refreshTokenPort, randomTokenGenerator, clock, refreshTokenTtl);
    }

    @Bean
    LoginUseCase loginUseCase(LoadUserPort loadUserPort, LoadMembershipPort loadMembershipPort,
                              PasswordHasher passwordHasher, SessionIssuer sessionIssuer) {
        return new LoginService(loadUserPort, loadMembershipPort, passwordHasher, sessionIssuer);
    }

    @Bean
    RefreshSessionUseCase refreshSessionUseCase(RefreshTokenPort refreshTokenPort, LoadUserPort loadUserPort,
                                                LoadMembershipPort loadMembershipPort, SessionIssuer sessionIssuer,
                                                Clock clock) {
        return new RefreshSessionService(refreshTokenPort, loadUserPort, loadMembershipPort, sessionIssuer, clock);
    }

    @Bean
    SwitchEstablishmentUseCase switchEstablishmentUseCase(LoadUserPort loadUserPort,
                                                          LoadMembershipPort loadMembershipPort,
                                                          RefreshTokenPort refreshTokenPort,
                                                          SessionIssuer sessionIssuer, Clock clock) {
        return new SwitchEstablishmentService(loadUserPort, loadMembershipPort, refreshTokenPort, sessionIssuer, clock);
    }

    @Bean
    ManageUnitsUseCase manageUnitsUseCase(UnitPort unitPort, LoadEstablishmentPort loadEstablishmentPort,
                                          SubscriptionPort subscriptionPort, Clock clock) {
        return new ManageUnitsService(unitPort, loadEstablishmentPort, subscriptionPort, clock);
    }

    @Bean
    LogoutUseCase logoutUseCase(RefreshTokenPort refreshTokenPort, StaffShiftPort staffShiftPort, Clock clock) {
        return new LogoutService(refreshTokenPort, staffShiftPort, clock);
    }

    @Bean
    GetCurrentAccountUseCase getCurrentAccountUseCase(LoadUserPort loadUserPort, LoadMembershipPort loadMembershipPort) {
        return new GetCurrentAccountService(loadUserPort, loadMembershipPort);
    }

    @Bean
    ListTeamUseCase listTeamUseCase(TeamMemberPort teamMemberPort) {
        return new ListTeamService(teamMemberPort);
    }

    @Bean
    AddTeamMemberUseCase addTeamMemberUseCase(TeamMemberPort teamMemberPort, PasswordHasher passwordHasher,
                                              SubscriptionPort subscriptionPort) {
        return new AddTeamMemberService(teamMemberPort, passwordHasher, subscriptionPort);
    }

    @Bean
    UpdateTeamMemberUseCase updateTeamMemberUseCase(TeamMemberPort teamMemberPort, PasswordHasher passwordHasher) {
        return new UpdateTeamMemberService(teamMemberPort, passwordHasher);
    }

    @Bean
    DeactivateTeamMemberUseCase deactivateTeamMemberUseCase(TeamMemberPort teamMemberPort) {
        return new DeactivateTeamMemberService(teamMemberPort);
    }

    @Bean
    ReactivateTeamMemberUseCase reactivateTeamMemberUseCase(TeamMemberPort teamMemberPort,
                                                            SubscriptionPort subscriptionPort) {
        return new ReactivateTeamMemberService(teamMemberPort, subscriptionPort);
    }

    @Bean
    StartPairingUseCase startPairingUseCase(DevicePairingPort devicePairingPort, RandomCodeGenerator randomCodeGenerator,
                                            RandomTokenGenerator randomTokenGenerator, Clock clock,
                                            @Value("${app.devices.pairing-ttl}") Duration pairingTtl) {
        return new StartPairingService(devicePairingPort, randomCodeGenerator, randomTokenGenerator, clock, pairingTtl);
    }

    @Bean
    InviteDeviceUseCase inviteDeviceUseCase(DevicePairingPort devicePairingPort, DevicePort devicePort,
                                            RandomCodeGenerator randomCodeGenerator,
                                            RandomTokenGenerator randomTokenGenerator,
                                            TableDisplayRenderer tableDisplayRenderer, Clock clock,
                                            @Value("${app.devices.invite-ttl}") Duration inviteTtl,
                                            @Value("${app.public-url}") String publicUrl) {
        return new InviteDeviceService(devicePairingPort, devicePort, randomCodeGenerator, randomTokenGenerator,
                tableDisplayRenderer, clock, inviteTtl, publicUrl);
    }

    @Bean
    LinkDeviceUseCase linkDeviceUseCase(DevicePairingPort devicePairingPort, DevicePort devicePort, Clock clock) {
        return new LinkDeviceService(devicePairingPort, devicePort, clock);
    }

    @Bean
    ClaimPairingUseCase claimPairingUseCase(DevicePairingPort devicePairingPort, DevicePort devicePort,
                                            RandomTokenGenerator randomTokenGenerator, Clock clock) {
        return new ClaimPairingService(devicePairingPort, devicePort, randomTokenGenerator, clock);
    }

    @Bean
    ListDevicesUseCase listDevicesUseCase(DevicePort devicePort) {
        return new ListDevicesService(devicePort);
    }

    @Bean
    UnlinkDeviceUseCase unlinkDeviceUseCase(DevicePort devicePort, DeviceSessionPort deviceSessionPort,
                                            StaffShiftPort staffShiftPort, Clock clock) {
        return new UnlinkDeviceService(devicePort, deviceSessionPort, staffShiftPort, clock);
    }

    /** Não é caso de uso: é a peça que identifica o aparelho pelo token do cookie. */
    @Bean
    DeviceAuthenticator deviceAuthenticator(DevicePort devicePort, Clock clock) {
        return new DeviceAuthenticator(devicePort, clock);
    }

    @Bean
    CurrentDeviceUseCase currentDeviceUseCase(DeviceAuthenticator deviceAuthenticator) {
        return new CurrentDeviceService(deviceAuthenticator);
    }

    @Bean
    ListCourierDevicesUseCase listCourierDevicesUseCase(CurrentDeviceUseCase currentDeviceUseCase) {
        return new ListCourierDevicesService(currentDeviceUseCase);
    }

    @Bean
    ListPinMembersUseCase listPinMembersUseCase(DeviceAuthenticator deviceAuthenticator, TeamMemberPort teamMemberPort) {
        return new ListPinMembersService(deviceAuthenticator, teamMemberPort);
    }

    @Bean
    PinLoginUseCase pinLoginUseCase(DeviceAuthenticator deviceAuthenticator, TeamMemberPort teamMemberPort,
                                    PinLockoutPort pinLockoutPort, PasswordHasher passwordHasher,
                                    LoadUserPort loadUserPort, LoadMembershipPort loadMembershipPort,
                                    SessionIssuer sessionIssuer, DeviceSessionPort deviceSessionPort,
                                    StaffShiftPort staffShiftPort, Clock clock) {
        return new PinLoginService(deviceAuthenticator, teamMemberPort, pinLockoutPort, passwordHasher, loadUserPort,
                loadMembershipPort, sessionIssuer, deviceSessionPort, staffShiftPort, clock);
    }

    @Bean
    ListSectorsUseCase listSectorsUseCase(SectorPort sectorPort) {
        return new ListSectorsService(sectorPort);
    }

    @Bean
    CreateSectorUseCase createSectorUseCase(SectorPort sectorPort, SubscriptionPort subscriptionPort) {
        return new CreateSectorService(sectorPort, subscriptionPort);
    }

    @Bean
    RenameSectorUseCase renameSectorUseCase(SectorPort sectorPort) {
        return new RenameSectorService(sectorPort);
    }

    @Bean
    DeactivateSectorUseCase deactivateSectorUseCase(SectorPort sectorPort) {
        return new DeactivateSectorService(sectorPort);
    }

    @Bean
    ActivateSectorUseCase activateSectorUseCase(SectorPort sectorPort) {
        return new ActivateSectorService(sectorPort);
    }

    @Bean
    ListTablesUseCase listTablesUseCase(DiningTablePort diningTablePort, TableActivityPort tableActivityPort) {
        return new ListTablesService(diningTablePort, tableActivityPort);
    }

    @Bean
    CreateTableUseCase createTableUseCase(SectorPort sectorPort, DiningTablePort diningTablePort,
                                          RandomTokenGenerator randomTokenGenerator, SubscriptionPort subscriptionPort,
                                          Clock clock) {
        return new CreateTableService(sectorPort, diningTablePort, randomTokenGenerator, subscriptionPort, clock);
    }

    @Bean
    UpdateTableUseCase updateTableUseCase(SectorPort sectorPort, DiningTablePort diningTablePort,
                                          SubscriptionPort subscriptionPort, ReportSummaryPort reportSummaryPort) {
        return new UpdateTableService(sectorPort, diningTablePort, subscriptionPort, reportSummaryPort);
    }

    @Bean
    RotateTableTokenUseCase rotateTableTokenUseCase(DiningTablePort diningTablePort,
                                                    RandomTokenGenerator randomTokenGenerator, Clock clock) {
        return new RotateTableTokenService(diningTablePort, randomTokenGenerator, clock);
    }

    /**
     * Um bean só atende aos dois casos de uso de impressão: o TableDisplayService implementa as
     * duas portas, e o Spring o injeta onde pedirem qualquer uma delas.
     */
    @Bean
    TableDisplayService tableDisplayService(DiningTablePort diningTablePort, SectorPort sectorPort,
                                            BrandPort brandPort, MediaStoragePort mediaStoragePort,
                                            TableDisplayRenderer tableDisplayRenderer,
                                            @Value("${app.public-url}") String publicUrl) {
        return new TableDisplayService(diningTablePort, sectorPort, brandPort, mediaStoragePort, tableDisplayRenderer,
                publicUrl);
    }

    @Bean
    ViewPublicTableUseCase viewPublicTableUseCase(DiningTablePort diningTablePort, SectorPort sectorPort,
                                                  BrandPort brandPort, MediaStoragePort mediaStoragePort,
                                                  SubscriptionPort subscriptionPort, Clock clock) {
        return new ViewPublicTableService(diningTablePort, sectorPort, brandPort, mediaStoragePort, subscriptionPort,
                clock);
    }

    // Cardápio (Guia 9)

    @Bean
    ListMenuCategoriesUseCase listMenuCategoriesUseCase(MenuCategoryPort menuCategoryPort) {
        return new ListMenuCategoriesService(menuCategoryPort);
    }

    @Bean
    CreateMenuCategoryUseCase createMenuCategoryUseCase(MenuCategoryPort menuCategoryPort) {
        return new CreateMenuCategoryService(menuCategoryPort);
    }

    @Bean
    RenameMenuCategoryUseCase renameMenuCategoryUseCase(MenuCategoryPort menuCategoryPort) {
        return new RenameMenuCategoryService(menuCategoryPort);
    }

    @Bean
    DeactivateMenuCategoryUseCase deactivateMenuCategoryUseCase(MenuCategoryPort menuCategoryPort) {
        return new DeactivateMenuCategoryService(menuCategoryPort);
    }

    @Bean
    ReorderMenuCategoriesUseCase reorderMenuCategoriesUseCase(MenuCategoryPort menuCategoryPort) {
        return new ReorderMenuCategoriesService(menuCategoryPort);
    }

    @Bean
    ListProductsUseCase listProductsUseCase(ProductPort productPort, ProductMediaPort productMediaPort) {
        return new ListProductsService(productPort, productMediaPort);
    }

    @Bean
    GetProductUseCase getProductUseCase(ProductPort productPort) {
        return new GetProductService(productPort);
    }

    // Opções dos produtos (ADR 0010): a biblioteca de grupos e os tamanhos e grupos de cada produto

    @Bean
    ListOptionGroupsUseCase listOptionGroupsUseCase(OptionGroupPort optionGroupPort) {
        return new ListOptionGroupsService(optionGroupPort);
    }

    @Bean
    GetOptionGroupUseCase getOptionGroupUseCase(OptionGroupPort optionGroupPort) {
        return new GetOptionGroupService(optionGroupPort);
    }

    /** A grade de preços dos grupos: um serviço só para ler e salvar (complemento da ADR 0010). */
    @Bean
    OptionGroupPricesService optionGroupPricesService(OptionGroupPort optionGroupPort, ProductPort productPort,
                                                      ProductOptionsPort productOptionsPort) {
        return new OptionGroupPricesService(optionGroupPort, productPort, productOptionsPort);
    }

    @Bean
    CreateOptionGroupUseCase createOptionGroupUseCase(OptionGroupPort optionGroupPort) {
        return new CreateOptionGroupService(optionGroupPort);
    }

    @Bean
    UpdateOptionGroupUseCase updateOptionGroupUseCase(OptionGroupPort optionGroupPort) {
        return new UpdateOptionGroupService(optionGroupPort);
    }

    @Bean
    DeactivateOptionGroupUseCase deactivateOptionGroupUseCase(OptionGroupPort optionGroupPort) {
        return new DeactivateOptionGroupService(optionGroupPort);
    }

    @Bean
    ChangeOptionItemAvailabilityUseCase changeOptionItemAvailabilityUseCase(OptionGroupPort optionGroupPort) {
        return new ChangeOptionItemAvailabilityService(optionGroupPort);
    }

    @Bean
    GetProductOptionsUseCase getProductOptionsUseCase(ProductPort productPort, ProductOptionsPort productOptionsPort) {
        return new GetProductOptionsService(productPort, productOptionsPort);
    }

    @Bean
    UpdateProductOptionsUseCase updateProductOptionsUseCase(ProductPort productPort, OptionGroupPort optionGroupPort,
                                                            ProductOptionsPort productOptionsPort) {
        return new UpdateProductOptionsService(productPort, optionGroupPort, productOptionsPort);
    }

    @Bean
    ChangeVariantAvailabilityUseCase changeVariantAvailabilityUseCase(ProductOptionsPort productOptionsPort) {
        return new ChangeVariantAvailabilityService(productOptionsPort);
    }

    @Bean
    CreateProductUseCase createProductUseCase(MenuCategoryPort menuCategoryPort, ProductPort productPort,
                                              ProductStatusHistoryPort productStatusHistoryPort, Clock clock) {
        return new CreateProductService(menuCategoryPort, productPort, productStatusHistoryPort, clock);
    }

    @Bean
    UpdateProductUseCase updateProductUseCase(MenuCategoryPort menuCategoryPort, ProductPort productPort,
                                              ProductStatusHistoryPort productStatusHistoryPort, Clock clock) {
        return new UpdateProductService(menuCategoryPort, productPort, productStatusHistoryPort, clock);
    }

    @Bean
    ChangeProductAvailabilityUseCase changeProductAvailabilityUseCase(ProductPort productPort,
                                                                      ProductStatusHistoryPort productStatusHistoryPort,
                                                                      Clock clock) {
        return new ChangeProductAvailabilityService(productPort, productStatusHistoryPort, clock);
    }

    @Bean
    DeactivateProductUseCase deactivateProductUseCase(ProductPort productPort) {
        return new DeactivateProductService(productPort);
    }

    @Bean
    ReorderProductsUseCase reorderProductsUseCase(MenuCategoryPort menuCategoryPort, ProductPort productPort) {
        return new ReorderProductsService(menuCategoryPort, productPort);
    }

    // Fotos dos produtos (Guia 10)

    @Bean
    StartMediaUploadUseCase startMediaUploadUseCase(ProductPort productPort, OptionGroupPort optionGroupPort,
            ProductMediaPort productMediaPort,
                                                    MediaStoragePort mediaStoragePort) {
        return new StartMediaUploadService(productPort, optionGroupPort, productMediaPort, mediaStoragePort);
    }

    @Bean
    AddProductMediaUseCase addProductMediaUseCase(ProductPort productPort, OptionGroupPort optionGroupPort,
            ProductMediaPort productMediaPort,
                                                  MediaStoragePort mediaStoragePort,
                                                  ImageProcessorPort imageProcessorPort) {
        return new AddProductMediaService(productPort, optionGroupPort, productMediaPort, mediaStoragePort, imageProcessorPort);
    }

    @Bean
    ListProductMediaUseCase listProductMediaUseCase(ProductPort productPort, OptionGroupPort optionGroupPort,
            ProductMediaPort productMediaPort,
                                                    MediaStoragePort mediaStoragePort,
                                                    VideoHostingPort videoHostingPort) {
        return new ListProductMediaService(productPort, optionGroupPort, productMediaPort, mediaStoragePort, videoHostingPort);
    }

    @Bean
    RemoveProductMediaUseCase removeProductMediaUseCase(ProductMediaPort productMediaPort,
                                                        VideoHostingPort videoHostingPort) {
        return new RemoveProductMediaService(productMediaPort, videoHostingPort);
    }

    @Bean
    ReorderProductMediaUseCase reorderProductMediaUseCase(ProductPort productPort, OptionGroupPort optionGroupPort,
            ProductMediaPort productMediaPort) {
        return new ReorderProductMediaService(productPort, optionGroupPort, productMediaPort);
    }

    // Marca e aparência (Guia 11)

    @Bean
    GetBrandUseCase getBrandUseCase(BrandPort brandPort, MediaStoragePort mediaStoragePort) {
        return new GetBrandService(brandPort, mediaStoragePort);
    }

    @Bean
    UpdateBrandUseCase updateBrandUseCase(BrandPort brandPort, MediaStoragePort mediaStoragePort) {
        return new UpdateBrandService(brandPort, mediaStoragePort);
    }

    @Bean
    StartLogoUploadUseCase startLogoUploadUseCase(MediaStoragePort mediaStoragePort) {
        return new StartLogoUploadService(mediaStoragePort);
    }

    @Bean
    SetLogoUseCase setLogoUseCase(BrandPort brandPort, MediaStoragePort mediaStoragePort,
                                  ImageProcessorPort imageProcessorPort) {
        return new SetLogoService(brandPort, mediaStoragePort, imageProcessorPort);
    }

    @Bean
    RemoveLogoUseCase removeLogoUseCase(BrandPort brandPort, MediaStoragePort mediaStoragePort) {
        return new RemoveLogoService(brandPort, mediaStoragePort);
    }

    // Página da mesa (Guia 12)

    @Bean
    PublicMenuBuilder publicMenuBuilder(MenuCategoryPort menuCategoryPort, ProductMediaPort productMediaPort,
                                        ProductOptionsPort productOptionsPort, MediaStoragePort mediaStoragePort,
                                        VideoHostingPort videoHostingPort, PopularProductsPort popularProductsPort,
                                        Clock clock) {
        return new PublicMenuBuilder(menuCategoryPort, productMediaPort, productOptionsPort, mediaStoragePort,
                videoHostingPort, popularProductsPort, clock);
    }

    @Bean
    GetPublicMenuUseCase getPublicMenuUseCase(DiningTablePort diningTablePort, ProductPort productPort,
                                              PublicMenuBuilder publicMenuBuilder) {
        return new GetPublicMenuService(diningTablePort, productPort, publicMenuBuilder);
    }

    @Bean
    StartTableSessionUseCase startTableSessionUseCase(DiningTablePort diningTablePort,
                                                      TableSessionPort tableSessionPort,
                                                      PresenceRulePort presenceRulePort,
                                                      RandomTokenGenerator randomTokenGenerator,
                                                      TabMovePort tabMovePort, Clock clock) {
        return new StartTableSessionService(diningTablePort, tableSessionPort, presenceRulePort,
                randomTokenGenerator, tabMovePort, clock);
    }

    // Chamados (Guia 13), que publicam os avisos de tempo real (Guia 14)

    @Bean
    RequestCallUseCase requestCallUseCase(DiningTablePort diningTablePort, TableSessionPort tableSessionPort,
                                          CallPort callPort, SubscriptionPort subscriptionPort,
                                          EventPublisherPort eventPublisherPort,
                                          RandomCodeGenerator randomCodeGenerator, TabPort tabPort,
                                          OrderSettingsPort orderSettingsPort, Clock clock) {
        return new RequestCallService(diningTablePort, tableSessionPort, callPort, subscriptionPort, eventPublisherPort,
                randomCodeGenerator, tabPort, orderSettingsPort, clock);
    }

    @Bean
    ListTableCallsUseCase listTableCallsUseCase(DiningTablePort diningTablePort, TableSessionPort tableSessionPort,
                                                CallPort callPort, Clock clock) {
        return new ListTableCallsService(diningTablePort, tableSessionPort, callPort, clock);
    }

    @Bean
    CancelCallUseCase cancelCallUseCase(DiningTablePort diningTablePort, TableSessionPort tableSessionPort,
                                        CallPort callPort, EventPublisherPort eventPublisherPort, Clock clock) {
        return new CancelCallService(diningTablePort, tableSessionPort, callPort, eventPublisherPort, clock);
    }

    @Bean
    ListCallQueueUseCase listCallQueueUseCase(CallPort callPort) {
        return new ListCallQueueService(callPort);
    }

    @Bean
    AcceptCallUseCase acceptCallUseCase(CallPort callPort, EventPublisherPort eventPublisherPort, Clock clock) {
        return new AcceptCallService(callPort, eventPublisherPort, clock);
    }

    /** Um bean só atende à lista de bloqueados e ao desbloquear (o BlockedPhonesService implementa os dois). */
    @Bean
    BlockedPhonesService blockedPhonesService(TableSessionPort tableSessionPort, EventPublisherPort eventPublisherPort,
                                              Clock clock) {
        return new BlockedPhonesService(tableSessionPort, eventPublisherPort, clock);
    }

    @Bean
    ReleaseCallUseCase releaseCallUseCase(CallPort callPort, TableSessionPort tableSessionPort,
                                          EventPublisherPort eventPublisherPort, Clock clock) {
        return new ReleaseCallService(callPort, tableSessionPort, eventPublisherPort, clock);
    }

    @Bean
    FinishCallUseCase finishCallUseCase(CallPort callPort, EventPublisherPort eventPublisherPort, Clock clock) {
        return new FinishCallService(callPort, eventPublisherPort, clock);
    }

    // Tempo real (Guia 14)

    @Bean
    WatchStaffEventsUseCase watchStaffEventsUseCase(EventStreamPort eventStreamPort) {
        return new WatchStaffEventsService(eventStreamPort);
    }

    @Bean
    WatchTableEventsUseCase watchTableEventsUseCase(DiningTablePort diningTablePort,
                                                    TableSessionPort tableSessionPort,
                                                    EventStreamPort eventStreamPort, Clock clock) {
        return new WatchTableEventsService(diningTablePort, tableSessionPort, eventStreamPort, clock);
    }

    // Modo TV na TV vinculada (Guia 15)

    @Bean
    ListTvCallQueueUseCase listTvCallQueueUseCase(DeviceAuthenticator deviceAuthenticator, CallPort callPort) {
        return new ListTvCallQueueService(deviceAuthenticator, callPort);
    }

    @Bean
    WatchTvEventsUseCase watchTvEventsUseCase(DeviceAuthenticator deviceAuthenticator,
                                              EventStreamPort eventStreamPort) {
        return new WatchTvEventsService(deviceAuthenticator, eventStreamPort);
    }

    // Trava de presença (Guia 16)

    @Bean
    CheckPresenceUseCase checkPresenceUseCase(DiningTablePort diningTablePort, TableSessionPort tableSessionPort,
                                              PresenceRulePort presenceRulePort, Clock clock) {
        return new CheckPresenceService(diningTablePort, tableSessionPort, presenceRulePort, clock);
    }

    @Bean
    GetPresenceRuleUseCase getPresenceRuleUseCase(PresenceRulePort presenceRulePort, Clock clock) {
        return new GetPresenceRuleService(presenceRulePort, clock);
    }

    @Bean
    UpdatePresenceRuleUseCase updatePresenceRuleUseCase(PresenceRulePort presenceRulePort, Clock clock) {
        return new UpdatePresenceRuleService(presenceRulePort, clock);
    }

    @Bean
    DeclineCallUseCase declineCallUseCase(CallPort callPort, TabPort tabPort, TabRodizioPort tabRodizioPort,
                                          RodizioPhonePort rodizioPhonePort, EventPublisherPort eventPublisherPort,
                                          Clock clock) {
        return new DeclineCallService(callPort, tabPort, tabRodizioPort, rodizioPhonePort, eventPublisherPort, clock);
    }

    // Fim da trava de presença (Guia 17)

    @Bean
    BlockCallerUseCase blockCallerUseCase(CallPort callPort, TableSessionPort tableSessionPort,
                                          EventPublisherPort eventPublisherPort, Clock clock) {
        return new BlockCallerService(callPort, tableSessionPort, eventPublisherPort, clock);
    }

    @Bean
    EndExpiredSessionsUseCase endExpiredSessionsUseCase(TableSessionPort tableSessionPort, Clock clock) {
        return new EndExpiredSessionsService(tableSessionPort, clock);
    }

    // Pedido pelo celular (Guia 18)

    @Bean
    PlaceOrderUseCase placeOrderUseCase(DiningTablePort diningTablePort, TableSessionPort tableSessionPort,
                                        OrderSettingsPort orderSettingsPort, ProductPort productPort,
                                        ProductOptionsPort productOptionsPort, TabPort tabPort,
                                        OrderPort orderPort, TabRodizioPort tabRodizioPort, RodizioPort rodizioPort,
                                        RodizioPhonePort rodizioPhonePort, SubscriptionPort subscriptionPort,
                                        EventPublisherPort eventPublisherPort, Clock clock) {
        return new PlaceOrderService(diningTablePort, tableSessionPort, orderSettingsPort, productPort,
                productOptionsPort, tabPort, orderPort, tabRodizioPort, rodizioPort, rodizioPhonePort,
                subscriptionPort, eventPublisherPort, clock);
    }

    // Pedido lançado pela equipe (ADR 0011)

    @Bean
    PlaceStaffOrderUseCase placeStaffOrderUseCase(DiningTablePort diningTablePort, OrderSettingsPort orderSettingsPort,
                                                  ProductPort productPort, ProductOptionsPort productOptionsPort,
                                                  TabPort tabPort, OrderPort orderPort, TabRodizioPort tabRodizioPort,
                                                  RodizioPort rodizioPort, SubscriptionPort subscriptionPort,
                                                  EventPublisherPort eventPublisherPort,
                                                  DuplicateWarningPort duplicateWarningPort, Clock clock) {
        return new PlaceStaffOrderService(diningTablePort, orderSettingsPort, productPort, productOptionsPort, tabPort,
                orderPort, tabRodizioPort, rodizioPort, subscriptionPort, eventPublisherPort, duplicateWarningPort,
                clock);
    }

    @Bean
    TabPeopleUseCase tabPeopleUseCase(TabPort tabPort, TabPeoplePort tabPeoplePort) {
        return new TabPeopleService(tabPort, tabPeoplePort);
    }

    @Bean
    CloseExpiredShiftsUseCase closeExpiredShiftsUseCase(StaffShiftPort staffShiftPort, Clock clock) {
        return new CloseExpiredShiftsService(staffShiftPort, clock);
    }

    @Bean
    ManageCounterTabsUseCase manageCounterTabsUseCase(DiningTablePort diningTablePort, SectorPort sectorPort,
                                                      TabPort tabPort, SubscriptionPort subscriptionPort,
                                                      EventPublisherPort eventPublisherPort, Clock clock) {
        return new ManageCounterTabsService(diningTablePort, sectorPort, tabPort, subscriptionPort,
                eventPublisherPort, clock);
    }

    @Bean
    GetStaffOrderSheetUseCase getStaffOrderSheetUseCase(DiningTablePort diningTablePort,
                                                        OrderSettingsPort orderSettingsPort, TabPort tabPort,
                                                        OrderPort orderPort, TabRodizioPort tabRodizioPort,
                                                        RodizioPort rodizioPort, Clock clock) {
        return new GetStaffOrderSheetService(diningTablePort, orderSettingsPort, tabPort, orderPort, tabRodizioPort,
                rodizioPort, clock);
    }

    @Bean
    GetStaffMenuUseCase getStaffMenuUseCase(MenuCategoryPort menuCategoryPort, ProductPort productPort,
                                            ProductOptionsPort productOptionsPort) {
        return new GetStaffMenuService(menuCategoryPort, productPort, productOptionsPort);
    }

    @Bean
    ListTableOrdersUseCase listTableOrdersUseCase(DiningTablePort diningTablePort, TableSessionPort tableSessionPort,
                                                  OrderSettingsPort orderSettingsPort, TabPort tabPort,
                                                  OrderPort orderPort, TabRodizioPort tabRodizioPort,
                                                  RodizioPort rodizioPort, TabPaymentPort tabPaymentPort,
                                                  RodizioPhonePort rodizioPhonePort, ProductMediaPort productMediaPort,
                                                  MediaStoragePort mediaStoragePort, Clock clock) {
        return new ListTableOrdersService(diningTablePort, tableSessionPort, orderSettingsPort, tabPort, orderPort,
                tabRodizioPort, rodizioPort, tabPaymentPort, rodizioPhonePort, productMediaPort, mediaStoragePort,
                clock);
    }

    @Bean
    CancelOrderItemUseCase cancelOrderItemUseCase(DiningTablePort diningTablePort, TableSessionPort tableSessionPort,
                                                  OrderPort orderPort, EventPublisherPort eventPublisherPort,
                                                  Clock clock) {
        return new CancelOrderItemService(diningTablePort, tableSessionPort, orderPort, eventPublisherPort, clock);
    }

    @Bean
    GetOrderSettingsUseCase getOrderSettingsUseCase(OrderSettingsPort orderSettingsPort, Clock clock) {
        return new GetOrderSettingsService(orderSettingsPort, clock);
    }

    @Bean
    UpdateOrderSettingsUseCase updateOrderSettingsUseCase(OrderSettingsPort orderSettingsPort, Clock clock) {
        return new UpdateOrderSettingsService(orderSettingsPort, clock);
    }

    // A cobrança do delivery por pedido aceito (ADR 0017, D2.4): um serviço para os dois casos de uso.
    @Bean
    DeliveryBillingService deliveryBillingService(DeliveryBillingPort deliveryBillingPort,
                                                  SubscriptionPort subscriptionPort,
                                                  EstablishmentTimeZonePort establishmentTimeZonePort, Clock clock) {
        return new DeliveryBillingService(deliveryBillingPort, subscriptionPort, establishmentTimeZonePort, clock);
    }

    // Delivery e retirada (ADR 0016)
    @Bean
    GetDeliverySettingsUseCase getDeliverySettingsUseCase(DeliverySettingsPort deliverySettingsPort, Clock clock) {
        return new GetDeliverySettingsService(deliverySettingsPort, clock);
    }

    @Bean
    UpdateDeliverySettingsUseCase updateDeliverySettingsUseCase(DeliverySettingsPort deliverySettingsPort,
                                                                DeliveryPlacesPort deliveryPlacesPort,
                                                                RandomTokenGenerator randomTokenGenerator,
                                                                DeliveryBillingPort deliveryBillingPort,
                                                                Clock clock) {
        return new UpdateDeliverySettingsService(deliverySettingsPort, deliveryPlacesPort, randomTokenGenerator,
                deliveryBillingPort, clock);
    }

    // O link do delivery e o pedido de retirada (ADR 0016, D1.2)

    @Bean
    GetStorefrontUseCase getStorefrontUseCase(StorefrontPort storefrontPort, DeliverySettingsPort deliverySettingsPort,
                                              BrandPort brandPort, MediaStoragePort mediaStoragePort,
                                              EstablishmentTimeZonePort establishmentTimeZonePort,
                                              SubscriptionPort subscriptionPort, ProductPort productPort,
                                              PublicMenuBuilder publicMenuBuilder,
                                              WhatsAppAccountPort whatsAppAccountPort,
                                              DeliveryAreaPort deliveryAreaPort,
                                              DeliveryBillingPort deliveryBillingPort, Clock clock) {
        return new GetStorefrontService(storefrontPort, deliverySettingsPort, brandPort, mediaStoragePort,
                establishmentTimeZonePort, subscriptionPort, productPort, publicMenuBuilder, whatsAppAccountPort,
                deliveryAreaPort, deliveryBillingPort, clock);
    }

    // A entrega: a área, as faixas de taxa e os endereços do cliente (ADR 0016, seções 4 e 5; D2.1)

    @Bean
    ManageDeliveryAreaUseCase manageDeliveryAreaUseCase(DeliveryAreaPort deliveryAreaPort,
                                                        CustomerAddressPort customerAddressPort,
                                                        GeocodingPort geocodingPort, Clock clock) {
        return new ManageDeliveryAreaService(deliveryAreaPort, customerAddressPort, geocodingPort, clock);
    }

    @Bean
    CustomerAddressesUseCase customerAddressesUseCase(StorefrontPort storefrontPort,
                                                      DeliverySettingsPort deliverySettingsPort,
                                                      DeliveryAreaPort deliveryAreaPort,
                                                      CustomerSessionPort customerSessionPort,
                                                      CustomerPort customerPort,
                                                      CustomerAddressPort customerAddressPort,
                                                      PostalCodePort postalCodePort, GeocodingPort geocodingPort,
                                                      RoutingPort routingPort, Clock clock) {
        return new CustomerAddressesService(storefrontPort, deliverySettingsPort, deliveryAreaPort,
                customerSessionPort, customerPort, customerAddressPort, postalCodePort, geocodingPort, routingPort,
                clock);
    }

    @Bean
    ForgetExpiredPinsUseCase forgetExpiredPinsUseCase(CustomerAddressPort customerAddressPort,
                                                      DeliveryOrderPort deliveryOrderPort, Clock clock) {
        return new ForgetExpiredPinsService(customerAddressPort, deliveryOrderPort, clock);
    }

    @Bean
    IdentifyCustomerUseCase identifyCustomerUseCase(StorefrontPort storefrontPort,
                                                    DeliverySettingsPort deliverySettingsPort, BrandPort brandPort,
                                                    PhoneVerificationPort phoneVerificationPort,
                                                    CustomerPort customerPort, CustomerSessionPort customerSessionPort,
                                                    DeliveryOrderPort deliveryOrderPort, MessagingPort messagingPort,
                                                    WhatsAppAccountPort whatsAppAccountPort,
                                                    CustomerLinkPort customerLinkPort,
                                                    RandomCodeGenerator randomCodeGenerator,
                                                    RandomTokenGenerator randomTokenGenerator, Clock clock) {
        return new IdentifyCustomerService(storefrontPort, deliverySettingsPort, brandPort, phoneVerificationPort,
                customerPort, customerSessionPort, deliveryOrderPort, messagingPort, whatsAppAccountPort,
                customerLinkPort, randomCodeGenerator, randomTokenGenerator, clock);
    }

    // O WhatsApp do restaurante (ADR 0016, seções 3 e 11; D1.4)

    @Bean
    ConfirmPhoneByWhatsAppUseCase confirmPhoneByWhatsAppUseCase(StorefrontPort storefrontPort,
                                                                DeliverySettingsPort deliverySettingsPort,
                                                                BrandPort brandPort,
                                                                WhatsAppAccountPort whatsAppAccountPort,
                                                                WhatsAppConfirmationPort whatsAppConfirmationPort,
                                                                CustomerPort customerPort,
                                                                CustomerSessionPort customerSessionPort,
                                                                DeliveryOrderPort deliveryOrderPort,
                                                                RandomCodeGenerator randomCodeGenerator,
                                                                RandomTokenGenerator randomTokenGenerator,
                                                                Clock clock) {
        return new ConfirmPhoneByWhatsAppService(storefrontPort, deliverySettingsPort, brandPort, whatsAppAccountPort,
                whatsAppConfirmationPort, customerPort, customerSessionPort, deliveryOrderPort, randomCodeGenerator,
                randomTokenGenerator, clock);
    }

    @Bean
    ReceiveWhatsAppUseCase receiveWhatsAppUseCase(WhatsAppAccountPort whatsAppAccountPort,
                                                  WhatsAppConversationPort whatsAppConversationPort,
                                                  WhatsAppConfirmationPort whatsAppConfirmationPort,
                                                  CustomerLinkPort customerLinkPort,
                                                  DeliverySettingsPort deliverySettingsPort,
                                                  StorefrontPort storefrontPort, BrandPort brandPort,
                                                  EstablishmentTimeZonePort establishmentTimeZonePort,
                                                  MessagingPort messagingPort,
                                                  RandomTokenGenerator randomTokenGenerator, Clock clock,
                                                  @Value("${app.public-url}") String publicUrl) {
        return new ReceiveWhatsAppService(whatsAppAccountPort, whatsAppConversationPort, whatsAppConfirmationPort,
                customerLinkPort, deliverySettingsPort, storefrontPort, brandPort, establishmentTimeZonePort,
                messagingPort, randomTokenGenerator, clock, publicUrl);
    }

    @Bean
    ManageWhatsAppUseCase manageWhatsAppUseCase(WhatsAppAccountPort whatsAppAccountPort, BrandPort brandPort,
                                                StorefrontPort storefrontPort, Clock clock,
                                                @Value("${app.public-url}") String publicUrl) {
        return new ManageWhatsAppService(whatsAppAccountPort, brandPort, storefrontPort, clock, publicUrl);
    }

    @Bean
    NotifyDeliveryCustomerUseCase notifyDeliveryCustomerUseCase(DeliveryOrderPort deliveryOrderPort,
                                                                OrderPort orderPort, CustomerPort customerPort,
                                                                WhatsAppAccountPort whatsAppAccountPort,
                                                                WhatsAppConversationPort whatsAppConversationPort,
                                                                BrandPort brandPort,
                                                                EstablishmentTimeZonePort establishmentTimeZonePort,
                                                                MessagingPort messagingPort, Clock clock,
                                                                @Value("${app.public-url}") String publicUrl) {
        return new NotifyDeliveryCustomerService(deliveryOrderPort, orderPort, customerPort, whatsAppAccountPort,
                whatsAppConversationPort, brandPort, establishmentTimeZonePort, messagingPort, clock, publicUrl);
    }

    @Bean
    PlaceDeliveryOrderUseCase placeDeliveryOrderUseCase(StorefrontPort storefrontPort,
                                                        DeliverySettingsPort deliverySettingsPort,
                                                        EstablishmentTimeZonePort establishmentTimeZonePort,
                                                        SubscriptionPort subscriptionPort,
                                                        CustomerSessionPort customerSessionPort,
                                                        CustomerPort customerPort, DeliveryOrderPort deliveryOrderPort,
                                                        DeliveryPlacesPort deliveryPlacesPort,
                                                        DeliveryAreaPort deliveryAreaPort,
                                                        CustomerAddressPort customerAddressPort,
                                                        RoutingPort routingPort, ProductPort productPort,
                                                        ProductOptionsPort productOptionsPort, TabPort tabPort,
                                                        OrderPort orderPort, RandomTokenGenerator randomTokenGenerator,
                                                        EventPublisherPort eventPublisherPort,
                                                        DeliveryBillingPort deliveryBillingPort, Clock clock) {
        return new PlaceDeliveryOrderService(storefrontPort, deliverySettingsPort, establishmentTimeZonePort,
                subscriptionPort, customerSessionPort, customerPort, deliveryOrderPort, deliveryPlacesPort,
                deliveryAreaPort, customerAddressPort, routingPort, productPort, productOptionsPort, tabPort, orderPort,
                randomTokenGenerator, eventPublisherPort, deliveryBillingPort, clock);
    }

    /**
     * O painel Delivery e a viagem do entregador (D3.2): um bean só, que atende as duas portas
     * ({@code ManageDeliveryOrdersUseCase} e {@code DispatchDeliveryTripUseCase}), com os mesmos passos do pedido.
     */
    @Bean
    ManageDeliveryOrdersService manageDeliveryOrdersUseCase(DeliveryOrderPort deliveryOrderPort, OrderPort orderPort,
                                                            TabPort tabPort, DeliverySettingsPort deliverySettingsPort,
                                                            DeliveryTripPort deliveryTripPort,
                                                            TeamMemberPort teamMemberPort,
                                                            EstablishmentTimeZonePort establishmentTimeZonePort,
                                                            EventPublisherPort eventPublisherPort, Clock clock) {
        return new ManageDeliveryOrdersService(deliveryOrderPort, orderPort, tabPort, deliverySettingsPort,
                deliveryTripPort, teamMemberPort, establishmentTimeZonePort, eventPublisherPort, clock);
    }

    /** O app do entregador (D3.3): usa a viagem e o "Entregue" do painel, sempre como o entregador logado. */
    @Bean
    CourierDeliveriesUseCase courierDeliveriesUseCase(LoadMembershipPort loadMembershipPort,
                                                      DeliveryTripPort deliveryTripPort,
                                                      DeliveryOrderPort deliveryOrderPort, OrderPort orderPort,
                                                      DeliverySettingsPort deliverySettingsPort,
                                                      ManageDeliveryOrdersService manageDeliveryOrdersService) {
        return new CourierDeliveriesService(loadMembershipPort, deliveryTripPort, deliveryOrderPort, orderPort,
                deliverySettingsPort, manageDeliveryOrdersService, manageDeliveryOrdersService);
    }

    @Bean
    GetDeliveryOrderUseCase getDeliveryOrderUseCase(DeliveryOrderPort deliveryOrderPort, OrderPort orderPort,
                                                    BrandPort brandPort, DeliverySettingsPort deliverySettingsPort) {
        return new GetDeliveryOrderService(deliveryOrderPort, orderPort, brandPort, deliverySettingsPort);
    }

    // A cozinha e a confirmação do garçom (Guia 19)

    @Bean
    ListKitchenQueueUseCase listKitchenQueueUseCase(OrderPort orderPort, ProductMediaPort productMediaPort,
                                                    MediaStoragePort mediaStoragePort) {
        return new ListKitchenQueueService(orderPort, productMediaPort, mediaStoragePort);
    }

    @Bean
    ListPrintJobsUseCase listPrintJobsUseCase(KitchenPrintPort kitchenPrintPort, Clock clock) {
        return new ListPrintJobsService(kitchenPrintPort, clock);
    }

    @Bean
    ClaimPrintJobUseCase claimPrintJobUseCase(KitchenPrintPort kitchenPrintPort, OrderPort orderPort,
                                              EventPublisherPort eventPublisherPort, Clock clock) {
        return new ClaimPrintJobService(kitchenPrintPort, orderPort, eventPublisherPort, clock);
    }

    @Bean
    AdvanceOrderItemUseCase advanceOrderItemUseCase(OrderPort orderPort, DeliveryOrderPort deliveryOrderPort,
                                                    EventPublisherPort eventPublisherPort, Clock clock) {
        return new AdvanceOrderItemService(orderPort, deliveryOrderPort, eventPublisherPort, clock);
    }

    @Bean
    CancelOrderItemByStaffUseCase cancelOrderItemByStaffUseCase(OrderPort orderPort,
                                                                DeliveryOrderPort deliveryOrderPort,
                                                                EventPublisherPort eventPublisherPort, Clock clock) {
        return new CancelOrderItemByStaffService(orderPort, deliveryOrderPort, eventPublisherPort, clock);
    }

    @Bean
    ListWaitingOrdersUseCase listWaitingOrdersUseCase(OrderPort orderPort) {
        return new ListWaitingOrdersService(orderPort);
    }

    @Bean
    ReviewOrderUseCase reviewOrderUseCase(OrderPort orderPort, EventPublisherPort eventPublisherPort, Clock clock) {
        return new ReviewOrderService(orderPort, eventPublisherPort, clock);
    }

    // A comanda e o fechamento da conta (Guia 20)

    @Bean
    ListOpenTabsUseCase listOpenTabsUseCase(TabPort tabPort) {
        return new ListOpenTabsService(tabPort);
    }

    @Bean
    GetTabUseCase getTabUseCase(TabPort tabPort, OrderPort orderPort, CallPort callPort,
                                TabRodizioPort tabRodizioPort, TabPaymentPort tabPaymentPort,
                                TabMovePort tabMovePort, OrderSettingsPort orderSettingsPort) {
        return new GetTabService(tabPort, orderPort, callPort, tabRodizioPort, tabPaymentPort, tabMovePort,
                orderSettingsPort);
    }

    @Bean
    MoveTabUseCase moveTabUseCase(TabPort tabPort, DiningTablePort diningTablePort, OrderPort orderPort,
                                  TabPaymentPort tabPaymentPort, TabRodizioPort tabRodizioPort,
                                  RodizioPhonePort rodizioPhonePort, CallPort callPort,
                                  TableSessionPort tableSessionPort, TabMovePort tabMovePort,
                                  EventPublisherPort eventPublisherPort, Clock clock) {
        return new MoveTabService(tabPort, diningTablePort, orderPort, tabPaymentPort, tabRodizioPort,
                rodizioPhonePort, callPort, tableSessionPort, tabMovePort, eventPublisherPort, clock);
    }

    @Bean
    CloseTabUseCase closeTabUseCase(TabPort tabPort, OrderPort orderPort, CallPort callPort,
                                    TableSessionPort tableSessionPort, TabRodizioPort tabRodizioPort,
                                    TabPaymentPort tabPaymentPort, EventPublisherPort eventPublisherPort,
                                    OrderSettingsPort orderSettingsPort, Clock clock) {
        return new CloseTabService(tabPort, orderPort, callPort, tableSessionPort, tabRodizioPort, tabPaymentPort,
                eventPublisherPort, orderSettingsPort, clock);
    }

    @Bean
    ReceiveBillPaymentUseCase receiveBillPaymentUseCase(CallPort callPort, TabPort tabPort, OrderPort orderPort,
                                                        TabRodizioPort tabRodizioPort, TabPaymentPort tabPaymentPort,
                                                        EventPublisherPort eventPublisherPort,
                                                        OrderSettingsPort orderSettingsPort, Clock clock) {
        return new ReceiveBillPaymentService(callPort, tabPort, orderPort, tabRodizioPort, tabPaymentPort,
                eventPublisherPort, orderSettingsPort, clock);
    }

    // O salão ao vivo e o quadro do Modo TV (desenhos 7.1, 7.2 e 8.1)

    @Bean
    GetLiveFloorUseCase getLiveFloorUseCase(LiveFloorPort liveFloorPort, CallPort callPort, OrderPort orderPort,
                                            Clock clock) {
        return new GetLiveFloorService(liveFloorPort, callPort, orderPort, clock);
    }

    @Bean
    GetTvBoardUseCase getTvBoardUseCase(DeviceAuthenticator deviceAuthenticator, OrderPort orderPort,
                                        SectorPort sectorPort, LiveFloorPort liveFloorPort, Clock clock) {
        return new GetTvBoardService(deviceAuthenticator, orderPort, sectorPort, liveFloorPort, clock);
    }

    // O histórico de comandas (Guia 21)

    @Bean
    ListClosedTabsUseCase listClosedTabsUseCase(TabPort tabPort) {
        return new ListClosedTabsService(tabPort);
    }

    // O vídeo do prato (Guia 22)

    @Bean
    StartVideoUploadUseCase startVideoUploadUseCase(ProductPort productPort, OptionGroupPort optionGroupPort,
            ProductMediaPort productMediaPort,
                                                    VideoHostingPort videoHostingPort,
                                                    SubscriptionPort subscriptionPort) {
        return new StartVideoUploadService(productPort, optionGroupPort, productMediaPort, videoHostingPort, subscriptionPort);
    }

    @Bean
    SyncVideoUseCase syncVideoUseCase(ProductMediaPort productMediaPort, VideoHostingPort videoHostingPort) {
        return new SyncVideoService(productMediaPort, videoHostingPort);
    }

    // O cadastro do rodízio (Guia 24)

    @Bean
    ListRodiziosUseCase listRodiziosUseCase(RodizioPort rodizioPort) {
        return new ListRodiziosService(rodizioPort);
    }

    @Bean
    ManageRodiziosUseCase manageRodiziosUseCase(RodizioPort rodizioPort, ProductPort productPort, Clock clock) {
        return new ManageRodiziosService(rodizioPort, productPort, clock);
    }

    // O rodízio na mesa (Guia 25)

    @Bean
    QuoteRodiziosUseCase quoteRodiziosUseCase(RodizioPort rodizioPort, EstablishmentTimeZonePort timeZonePort,
                                              DiningTablePort diningTablePort, TableSessionPort tableSessionPort,
                                              MediaStoragePort mediaStoragePort, Clock clock) {
        return new QuoteRodiziosService(rodizioPort, timeZonePort, diningTablePort, tableSessionPort,
                mediaStoragePort, clock);
    }

    @Bean
    ActivateRodizioUseCase activateRodizioUseCase(DiningTablePort diningTablePort, RodizioPort rodizioPort,
                                                  EstablishmentTimeZonePort timeZonePort, TabPort tabPort,
                                                  TabRodizioPort tabRodizioPort, CallPort callPort,
                                                  RodizioPhonePort rodizioPhonePort,
                                                  EventPublisherPort eventPublisherPort, Clock clock) {
        return new ActivateRodizioService(diningTablePort, rodizioPort, timeZonePort, tabPort, tabRodizioPort,
                callPort, rodizioPhonePort, eventPublisherPort, clock);
    }

    @Bean
    ChangeRodizioGuestsUseCase changeRodizioGuestsUseCase(DiningTablePort diningTablePort, TabPort tabPort,
                                                          TabRodizioPort tabRodizioPort,
                                                          RodizioPhonePort rodizioPhonePort, CallPort callPort,
                                                          EventPublisherPort eventPublisherPort, Clock clock) {
        return new ChangeRodizioGuestsService(diningTablePort, tabPort, tabRodizioPort, rodizioPhonePort, callPort,
                eventPublisherPort, clock);
    }

    @Bean
    RodizioBannerUseCase rodizioBannerUseCase(RodizioPort rodizioPort, MediaStoragePort mediaStoragePort,
                                              ImageProcessorPort imageProcessorPort) {
        return new RodizioBannerService(rodizioPort, mediaStoragePort, imageProcessorPort);
    }

    @Bean
    JoinRodizioUseCase joinRodizioUseCase(DiningTablePort diningTablePort, TableSessionPort tableSessionPort,
                                          TabPort tabPort, TabRodizioPort tabRodizioPort,
                                          RodizioPhonePort rodizioPhonePort, CallPort callPort,
                                          EventPublisherPort eventPublisherPort, Clock clock) {
        return new JoinRodizioService(diningTablePort, tableSessionPort, tabPort, tabRodizioPort, rodizioPhonePort,
                callPort, eventPublisherPort, clock);
    }

    // O rodízio de passagem: o cartão e os passadores (Guia 27)

    @Bean
    TurnRodizioCardUseCase turnRodizioCardUseCase(DiningTablePort diningTablePort, TableSessionPort tableSessionPort,
                                                  TabPort tabPort, TabRodizioPort tabRodizioPort,
                                                  SubscriptionPort subscriptionPort,
                                                  EventPublisherPort eventPublisherPort,
                                                  RodizioCardHistoryPort rodizioCardHistoryPort, Clock clock) {
        return new TurnRodizioCardService(diningTablePort, tableSessionPort, tabPort, tabRodizioPort,
                subscriptionPort, eventPublisherPort, rodizioCardHistoryPort, clock);
    }

    @Bean
    ListPassagemTablesUseCase listPassagemTablesUseCase(TabRodizioPort tabRodizioPort) {
        return new ListPassagemTablesService(tabRodizioPort);
    }

    // O pedido de corte do rodízio de passagem (Guia 28)

    @Bean
    ListPassagemRequestsUseCase listPassagemRequestsUseCase(OrderPort orderPort) {
        return new ListPassagemRequestsService(orderPort);
    }

    // As notificações no celular da equipe (Guia 29)

    @Bean
    ManagePushUseCase managePushUseCase(PushSubscriptionPort pushSubscriptionPort, PushSenderPort pushSenderPort,
                                        Clock clock) {
        return new ManagePushService(pushSubscriptionPort, pushSenderPort, clock);
    }

    @Bean
    NotifyStaffUseCase notifyStaffUseCase(DiningTablePort diningTablePort, PushSubscriptionPort pushSubscriptionPort,
                                          PushSenderPort pushSenderPort) {
        return new NotifyStaffService(diningTablePort, pushSubscriptionPort, pushSenderPort);
    }

    // A assinatura e os limites do plano (Guia 30)

    @Bean
    GetSubscriptionUseCase getSubscriptionUseCase(SubscriptionPort subscriptionPort, Clock clock) {
        return new GetSubscriptionService(subscriptionPort, clock);
    }

    // Os relatórios (ADR 0013)

    @Bean
    GetReportContextUseCase getReportContextUseCase(SubscriptionPort subscriptionPort,
                                                    EstablishmentTimeZonePort establishmentTimeZonePort,
                                                    ReportActivityPort reportActivityPort, UnitPort unitPort,
                                                    Clock clock) {
        return new GetReportContextService(subscriptionPort, establishmentTimeZonePort, reportActivityPort, unitPort,
                clock);
    }

    @Bean
    GetUnitComparisonUseCase getUnitComparisonUseCase(SubscriptionPort subscriptionPort, UnitPort unitPort,
                                                      SalesReportPort salesReportPort,
                                                      KitchenReportPort kitchenReportPort,
                                                      TeamReportPort teamReportPort,
                                                      RatingReportPort ratingReportPort,
                                                      ReportSummaryPort reportSummaryPort, Clock clock) {
        return new GetUnitComparisonService(subscriptionPort, unitPort, salesReportPort, kitchenReportPort,
                teamReportPort, ratingReportPort, reportSummaryPort, clock);
    }

    @Bean
    GetOverviewReportUseCase getOverviewReportUseCase(SubscriptionPort subscriptionPort,
                                                      EstablishmentTimeZonePort establishmentTimeZonePort,
                                                      SectorPort sectorPort, SalesReportPort salesReportPort,
                                                      OperationReportPort operationReportPort,
                                                      KitchenReportPort kitchenReportPort,
                                                      RevenueGoalPort revenueGoalPort,
                                                      ReportSummaryPort reportSummaryPort, Clock clock) {
        return new GetOverviewReportService(subscriptionPort, establishmentTimeZonePort, sectorPort, salesReportPort,
                operationReportPort, kitchenReportPort, revenueGoalPort, reportSummaryPort, clock);
    }

    @Bean
    RefreshReportSummaryUseCase refreshReportSummaryUseCase(ReportSummaryPort reportSummaryPort, Clock clock) {
        return new RefreshReportSummaryService(reportSummaryPort, clock);
    }

    @Bean
    GetMenuReportUseCase getMenuReportUseCase(SubscriptionPort subscriptionPort,
                                              EstablishmentTimeZonePort establishmentTimeZonePort, SectorPort sectorPort,
                                              MenuCategoryPort menuCategoryPort, MenuReportPort menuReportPort,
                                              MenuInterestReportPort menuInterestReportPort, Clock clock) {
        return new GetMenuReportService(subscriptionPort, establishmentTimeZonePort, sectorPort, menuCategoryPort,
                menuReportPort, menuInterestReportPort, clock);
    }

    @Bean
    GetKitchenReportUseCase getKitchenReportUseCase(SubscriptionPort subscriptionPort,
                                                    EstablishmentTimeZonePort establishmentTimeZonePort,
                                                    SectorPort sectorPort, MenuCategoryPort menuCategoryPort,
                                                    KitchenReportPort kitchenReportPort, Clock clock) {
        return new GetKitchenReportService(subscriptionPort, establishmentTimeZonePort, sectorPort, menuCategoryPort,
                kitchenReportPort, clock);
    }

    @Bean
    GetTeamReportUseCase getTeamReportUseCase(SubscriptionPort subscriptionPort,
                                              EstablishmentTimeZonePort establishmentTimeZonePort,
                                              SectorPort sectorPort, TeamReportPort teamReportPort,
                                              RatingReportPort ratingReportPort, Clock clock) {
        return new GetTeamReportService(subscriptionPort, establishmentTimeZonePort, sectorPort, teamReportPort,
                ratingReportPort, clock);
    }

    @Bean
    GetTableReportUseCase getTableReportUseCase(SubscriptionPort subscriptionPort,
                                                EstablishmentTimeZonePort establishmentTimeZonePort,
                                                SectorPort sectorPort, TableReportPort tableReportPort, Clock clock) {
        return new GetTableReportService(subscriptionPort, establishmentTimeZonePort, sectorPort, tableReportPort,
                clock);
    }

    @Bean
    GetPhoneRodizioReportUseCase getPhoneRodizioReportUseCase(SubscriptionPort subscriptionPort,
                                                              EstablishmentTimeZonePort establishmentTimeZonePort,
                                                              SectorPort sectorPort,
                                                              PhoneRodizioReportPort phoneRodizioReportPort,
                                                              Clock clock) {
        return new GetPhoneRodizioReportService(subscriptionPort, establishmentTimeZonePort, sectorPort,
                phoneRodizioReportPort, clock);
    }

    @Bean
    AuthorizeReportExportUseCase authorizeReportExportUseCase(SubscriptionPort subscriptionPort) {
        return new AuthorizeReportExportService(subscriptionPort);
    }

    @Bean
    ManageReportAlertsUseCase manageReportAlertsUseCase(SubscriptionPort subscriptionPort,
                                                        ReportAlertPort reportAlertPort) {
        return new ManageReportAlertsService(subscriptionPort, reportAlertPort);
    }

    @Bean
    ManageRevenueGoalsUseCase manageRevenueGoalsUseCase(SubscriptionPort subscriptionPort,
                                                        EstablishmentTimeZonePort establishmentTimeZonePort,
                                                        RevenueGoalPort revenueGoalPort, Clock clock) {
        return new ManageRevenueGoalsService(subscriptionPort, establishmentTimeZonePort, revenueGoalPort, clock);
    }

    @Bean
    RecordMenuEventsUseCase recordMenuEventsUseCase(DiningTablePort diningTablePort,
                                                    TableSessionPort tableSessionPort, MenuEventPort menuEventPort,
                                                    Clock clock) {
        return new RecordMenuEventsService(diningTablePort, tableSessionPort, menuEventPort, clock);
    }

    @Bean
    PurgeMenuEventsUseCase purgeMenuEventsUseCase(MenuEventPort menuEventPort, Clock clock) {
        return new PurgeMenuEventsService(menuEventPort, clock);
    }

    @Bean
    SendReportAlertsUseCase sendReportAlertsUseCase(SubscriptionPort subscriptionPort, ReportAlertPort reportAlertPort,
                                                    DailySummaryPort dailySummaryPort,
                                                    PushSubscriptionPort pushSubscriptionPort,
                                                    PushSenderPort pushSenderPort, Clock clock) {
        return new SendReportAlertsService(subscriptionPort, reportAlertPort, dailySummaryPort, pushSubscriptionPort,
                pushSenderPort, clock);
    }

    @Bean
    ManageDailySummaryUseCase manageDailySummaryUseCase(SubscriptionPort subscriptionPort,
                                                        DailySummaryPort dailySummaryPort,
                                                        SalesReportPort salesReportPort,
                                                        KitchenReportPort kitchenReportPort,
                                                        RevenueGoalPort revenueGoalPort, RatingReportPort ratingReportPort,
                                                        EmailSenderPort emailSenderPort,
                                                        PushSubscriptionPort pushSubscriptionPort,
                                                        PushSenderPort pushSenderPort, Clock clock,
                                                        @Value("${app.public-url}") String publicUrl) {
        return new ManageDailySummaryService(subscriptionPort, dailySummaryPort, salesReportPort, kitchenReportPort,
                revenueGoalPort, ratingReportPort, emailSenderPort, pushSubscriptionPort, pushSenderPort, clock, publicUrl);
    }

    @Bean
    SendDailySummariesUseCase sendDailySummariesUseCase(SubscriptionPort subscriptionPort,
                                                        DailySummaryPort dailySummaryPort,
                                                        SalesReportPort salesReportPort,
                                                        KitchenReportPort kitchenReportPort,
                                                        RevenueGoalPort revenueGoalPort, RatingReportPort ratingReportPort,
                                                        EmailSenderPort emailSenderPort,
                                                        PushSubscriptionPort pushSubscriptionPort,
                                                        PushSenderPort pushSenderPort, Clock clock,
                                                        @Value("${app.public-url}") String publicUrl) {
        return new SendDailySummariesService(subscriptionPort, dailySummaryPort, salesReportPort, kitchenReportPort,
                revenueGoalPort, ratingReportPort, emailSenderPort, pushSubscriptionPort, pushSenderPort, clock, publicUrl);
    }

    @Bean
    GetSalesReportUseCase getSalesReportUseCase(SubscriptionPort subscriptionPort,
                                                EstablishmentTimeZonePort establishmentTimeZonePort,
                                                SectorPort sectorPort, SalesReportPort salesReportPort, Clock clock) {
        return new GetSalesReportService(subscriptionPort, establishmentTimeZonePort, sectorPort, salesReportPort,
                clock);
    }

    // O fim do teste grátis e a escolha do plano (Guia 31)

    @Bean
    RequestPlanUseCase requestPlanUseCase(SubscriptionPort subscriptionPort, LoadPlansPort loadPlansPort, Clock clock) {
        return new RequestPlanService(subscriptionPort, loadPlansPort, clock);
    }

    @Bean
    SendTrialNoticesUseCase sendTrialNoticesUseCase(TrialNoticePort trialNoticePort, EmailSenderPort emailSenderPort,
                                                    Clock clock, @Value("${app.public-url}") String publicUrl) {
        return new SendTrialNoticesService(trialNoticePort, emailSenderPort, clock, publicUrl);
    }

    // Esqueci a senha (Guia 33)

    @Bean
    RequestPasswordResetUseCase requestPasswordResetUseCase(LoadUserPort loadUserPort,
                                                            PasswordResetPort passwordResetPort,
                                                            RandomTokenGenerator randomTokenGenerator,
                                                            EmailSenderPort emailSenderPort, Clock clock,
                                                            @Value("${app.public-url}") String publicUrl) {
        return new RequestPasswordResetService(loadUserPort, passwordResetPort, randomTokenGenerator, emailSenderPort,
                clock, publicUrl);
    }

    @Bean
    ResetPasswordUseCase resetPasswordUseCase(PasswordResetPort passwordResetPort, PasswordHasher passwordHasher,
                                              Clock clock) {
        return new ResetPasswordService(passwordResetPort, passwordHasher, clock);
    }

    @Bean
    RateServiceUseCase rateServiceUseCase(DiningTablePort diningTablePort, TableSessionPort tableSessionPort,
                                          RatingPort ratingPort, TabPort tabPort, OrderPort orderPort,
                                          EventPublisherPort eventPublisherPort, Clock clock) {
        return new RateServiceService(diningTablePort, tableSessionPort, ratingPort, tabPort, orderPort,
                eventPublisherPort, clock);
    }

    @Bean
    ManageRatingsUseCase manageRatingsUseCase(RatingPort ratingPort,
                                              EstablishmentTimeZonePort establishmentTimeZonePort, Clock clock) {
        return new ManageRatingsService(ratingPort, establishmentTimeZonePort, clock);
    }
}
