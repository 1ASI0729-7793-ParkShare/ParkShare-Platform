package com.acme.parkshare.platform.booking.application.internal.commandservices;

import com.acme.parkshare.platform.booking.application.commandservices.ReservationCommandFailure;
import com.acme.parkshare.platform.booking.application.commandservices.ReservationCommandService;
import com.acme.parkshare.platform.booking.application.commands.CreateReservationCommand;
import com.acme.parkshare.platform.booking.application.commands.UpdateReservationStatusCommand;
import com.acme.parkshare.platform.booking.domain.model.aggregates.Reservation;
import com.acme.parkshare.platform.booking.domain.repositories.ParkingListingRepository;
import com.acme.parkshare.platform.booking.domain.repositories.ReservationRepository;
import com.acme.parkshare.platform.shared.application.result.Result;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.acme.parkshare.platform.booking.domain.model.events.ReservationCompletedEvent;
import java.time.Clock;
import java.time.Instant;

@Service
@Transactional
public class ReservationCommandServiceImpl implements ReservationCommandService {

    private final ReservationRepository repository;
    private final ParkingListingRepository listingRepository;
    private final Clock clock;
    private final ApplicationEventPublisher eventPublisher;

    public ReservationCommandServiceImpl(ReservationRepository repository,
                                         ParkingListingRepository listingRepository, Clock clock,
                                         ApplicationEventPublisher eventPublisher) {
        this.repository = repository;
        this.listingRepository = listingRepository;
        this.clock = clock;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public Result<Reservation, ReservationCommandFailure> handle(CreateReservationCommand command) {
        var listing = listingRepository.findById(command.parkingListingId());
        if (listing.isEmpty()) {
            return Result.failure(new ReservationCommandFailure.NotFound());
        }
        if (repository.countActiveByParkingListingId(command.parkingListingId()) >= listing.get().getCapacity()) {
            return Result.failure(new ReservationCommandFailure.NoSpacesAvailable());
        }
        var reservation = Reservation.create(
                command.parkingListingId(),
                command.ownerId(),
                command.driverId(),
                command.driverName(),
                command.vehiclePlate(),
                command.vehicleModel(),
                command.spaceName(),
                command.spaceAddress(),
                command.hourlyRate(),
                command.plannedEntry(),
                command.plannedHours(),
                Instant.now(clock)
        );
        return Result.success(repository.save(reservation));
    }

    @Override
    public Result<Reservation, ReservationCommandFailure> handle(UpdateReservationStatusCommand command) {
        var existing = repository.findById(command.id());
        if (existing.isEmpty()) {
            return Result.failure(new ReservationCommandFailure.NotFound());
        }
        var current = existing.get();
        Instant now = Instant.now(clock);
        if ("cancelled".equals(command.newStatus())
                && !("requested".equals(current.getStatus()) || "confirmed".equals(current.getStatus()))) {
            return Result.failure(new ReservationCommandFailure.InvalidStatus(
                    "Only a reservation that has not started can be cancelled"));
        }
        Reservation updated = switch (command.newStatus()) {
            case "confirmed" -> current.confirm(now);
            case "cancelled" -> current.cancel(now);
            case "in-use" -> current.start(now);
            case "completed" -> current.finish(now);
            default -> null;
        };
        if (updated == null) {
            return Result.failure(new ReservationCommandFailure.InvalidStatus(
                    "Unknown status transition: " + command.newStatus()));
        }
        var saved = repository.save(updated);
        if ("completed".equals(saved.getStatus()) && !"completed".equals(current.getStatus())) {
            eventPublisher.publishEvent(new ReservationCompletedEvent(
                    saved.getId(), saved.getOwnerId(), saved.getDriverName(), saved.getSpaceName(),
                    saved.getStartedAt(), saved.getEndedAt(), saved.getPlannedHours(),
                    saved.getTotalCost(), now));
        }
        return Result.success(saved);
    }
}
