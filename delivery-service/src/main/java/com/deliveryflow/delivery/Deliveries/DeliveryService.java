package com.deliveryflow.delivery.deliveries;

import java.util.List;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.deliveryflow.delivery.Exception.DestinationNotSupportedException;
import com.deliveryflow.delivery.Exception.HubConfigurationException;
import com.deliveryflow.delivery.Exception.NotFoundDeliveryOrderByIdException;
import com.deliveryflow.delivery.Exception.UnCorrectDeliveriesInfoException;
import com.deliveryflow.delivery.Hub.HubEntity;
import com.deliveryflow.delivery.Hub.HubMapper;
import com.deliveryflow.delivery.Hub.HubRepository;
import com.deliveryflow.delivery.Hub.HubType;
import com.deliveryflow.delivery.Hub.InfoAboutHub;
import com.deliveryflow.delivery.Order.InfoAboutDeliveryOrder;
import com.deliveryflow.delivery.Order.OrderDeliveriesResponse;
import com.deliveryflow.delivery.Order.OrderMapper;





@Service
public class DeliveryService {

    private final DeliveriesRepository DR;
    private final HubRepository HR;

    public DeliveryService(DeliveriesRepository DeliveryRepository,
      HubRepository HubRepository
    ){
        this.DR=DeliveryRepository;
        this.HR=HubRepository;
    }

    public CreateDeliveryResponse CreateDeliveryOrder(CreateDeliveryRequest request){
        if (DR.findBySellerOrderId(request.sellerOrderId()).isPresent()){
            DeliveriesEntity entity=DR.findBySellerOrderId(request.sellerOrderId()).get();
            if (entity.equals(DeliveryMapper.RequestTransformInEntity(request))){
                return CreateDeliveryResponse.builder()
                    .response(DeliveryMapper.EntityTransformInResponse(entity))
                    .chois(true).build();
            }
            else{
                throw new UnCorrectDeliveriesInfoException(
                    "Delivery with this ID already exists, but the information does not match the existing record."
                );
            }
        }

        HubEntity mainHub=findMainHub();
        HubEntity destinationHub=HR.findByServedCity(
            request.deliveryAddress().countryCode(), request.deliveryAddress().city()
        ).orElseThrow(()->new DestinationNotSupportedException(request.deliveryAddress().city()));

        DeliveriesEntity entity=DeliveryMapper.RequestTransformInEntity(request);
        entity.setOriginHubId(mainHub.getId());
        entity.setDestinationHubId(destinationHub.getId());

        try{
            DeliveriesEntity saved=DR.saveAndFlush(entity);
            return CreateDeliveryResponse.builder()
                .response(DeliveryMapper.EntityTransformInResponse(saved))
                .chois(false).build();
        }
        catch(DataIntegrityViolationException ex){
            if (DR.findBySellerOrderId(request.sellerOrderId()).isPresent()){
                DeliveriesEntity saved=DR.findBySellerOrderId(request.sellerOrderId()).get();
                if (saved.equals(DeliveryMapper.RequestTransformInEntity(request))){
                    return CreateDeliveryResponse.builder()
                        .response(DeliveryMapper.EntityTransformInResponse(saved))
                        .chois(true).build();
                }
                else{
                    throw new UnCorrectDeliveriesInfoException(
                        "Delivery with this ID already exists, but the information does not match the existing record."
                    );
                }
            }
            throw ex;
        }
    }
    private HubEntity findMainHub() {
        return HR.findByType(HubType.MAIN_MOSCOW)
            .orElseThrow(() -> new HubConfigurationException("Главный московский пункт не настроен."));
    }

    public InfoAboutDeliveryOrder showPartOrder(UUID deliveryId){
        DeliveriesEntity entity=DR.findById(deliveryId).
        orElseThrow(()->new NotFoundDeliveryOrderByIdException
            ("Delivery Order with this id not found"));
        HubEntity mainHub = findMainHub();
        HubEntity destinationHub = HR.findByServedCity(
            entity.getDeliveryCountryCode(), entity.getDeliveryCity()
        ).orElseThrow(() -> new HubConfigurationException(
            "Для сохранённой доставки отсутствует пункт города получателя."
        ));

        return OrderMapper.toDto(entity, mainHub, destinationHub);
    }

    public List<InfoAboutHub> showAllHubs(){
        return HR.findAll().stream().map(HubMapper::toDto).toList();
    }

    public OrderDeliveriesResponse showOrder(Long orderId) {
        var items = DR.findAllByOrderIdOrderBySellerOrderIdAsc(orderId).stream()
            .map(DeliveryMapper::EntityTransformInResponse)
            .toList();
        return new OrderDeliveriesResponse(orderId, items);
    }
}
