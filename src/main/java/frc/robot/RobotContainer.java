// Copyright (c) FIRST and other WPILib contributors.
// Open Source Software; you can modify and/or share it under the terms of
// the WPILib BSD license file in the root directory of this project.

package frc.robot;

import static edu.wpi.first.units.Units.*;

import com.ctre.phoenix6.swerve.SwerveModule.DriveRequestType;
import com.ctre.phoenix6.swerve.SwerveRequest;

import edu.wpi.first.math.geometry.Rotation2d;
import edu.wpi.first.wpilibj2.command.Command;
import edu.wpi.first.wpilibj2.command.Commands;
import edu.wpi.first.wpilibj2.command.button.CommandXboxController;
import edu.wpi.first.wpilibj2.command.button.RobotModeTriggers;
import edu.wpi.first.wpilibj2.command.sysid.SysIdRoutine.Direction;

import frc.robot.generated.TunerConstants;
import frc.robot.subsystems.CANFuelSubsystem;
import frc.robot.subsystems.CommandSwerveDrivetrain;

public class RobotContainer {
    private double MaxSpeed = 1 * TunerConstants.kSpeedAt12Volts.in(MetersPerSecond); // kSpeedAt12Volts desired top speed
    private double MaxAngularRate = RotationsPerSecond.of(0.750).in(RadiansPerSecond); // 3/4 of a rotation per second max angular velocity

    /* Setting up bindings for necessary control of the swerve drive platform */
    private final SwerveRequest.FieldCentric drive = new SwerveRequest.FieldCentric()
            .withDeadband(MaxSpeed * 0.1).withRotationalDeadband(MaxAngularRate * 0.1) // Add a 10% deadband
            .withDriveRequestType(DriveRequestType.OpenLoopVoltage); // Use open-loop control for drive motors
    private final SwerveRequest.SwerveDriveBrake brake = new SwerveRequest.SwerveDriveBrake();
    private final SwerveRequest.PointWheelsAt point = new SwerveRequest.PointWheelsAt();

    private final Telemetry logger = new Telemetry(MaxSpeed);

    private final CommandXboxController XBoxController = new CommandXboxController(0);

    public final CommandSwerveDrivetrain drivetrain = TunerConstants.createDrivetrain();

    private final CANFuelSubsystem fuelSubsystem = new CANFuelSubsystem();

    public RobotContainer() {
        configureBindings();
    }



    private void configureBindings() {
        // Note that X is defined as forward according to WPILib convention,
        // and Y is defined as to the left according to WPILib convention.
        drivetrain.setDefaultCommand(
            // Drivetrain will execute this command periodically
            drivetrain.applyRequest(() ->
                drive.withVelocityX(-XBoxController.getLeftY() * MaxSpeed) // Drive forward with negative Y (forward)
                    .withVelocityY(-XBoxController.getLeftX() * MaxSpeed) // Drive left with negative X (left)
                    .withRotationalRate(-XBoxController.getRightX() * MaxAngularRate) // Drive counterclockwise with negative X (left)
            )
        );


        //Intake the fuel with the A button on the main driver controller. This will run the intake and feeder motors to intake fuel.
        XBoxController.a().onTrue(fuelSubsystem.runOnce(fuelSubsystem::intake));

        //Stop the intake with the release of the A button on the main driver controller. This will stop the intake and feeder motors.
        XBoxController.a().onFalse(fuelSubsystem.runOnce(fuelSubsystem::stop));

        //Eject the fuel with the A and B buttons on the main driver controller. This will run the intake and feeder motors to eject fuel.
        XBoxController.a().and(XBoxController.b()).onTrue(fuelSubsystem.runOnce(fuelSubsystem::eject));

        //Fire the fuel with the left trigger on the main driver controller. This will run the intake and feeder motors to launch fuel.
        XBoxController.leftTrigger().onTrue(fuelSubsystem.runOnce(fuelSubsystem::launch));

        //Stop the intake and feeder with the release of the left trigger on the main driver controller. This will stop the intake and feeder motors.
        XBoxController.leftTrigger().onFalse(fuelSubsystem.runOnce(fuelSubsystem::stop));


        // Idle while the robot is disabled. This ensures the configured
        // neutral mode is applied to the drive motors while disabled.
        final var idle = new SwerveRequest.Idle();
        RobotModeTriggers.disabled().whileTrue(
            drivetrain.applyRequest(() -> idle).ignoringDisable(true)
        );

        XBoxController.x().whileTrue(drivetrain.applyRequest(() -> brake));
        XBoxController.y().whileTrue(drivetrain.applyRequest(() ->
            point.withModuleDirection(new Rotation2d(-XBoxController.getLeftY(), -XBoxController.getLeftX()))
        ));

        // Run SysId routines when holding back/start and X/Y.
        // Note that each routine should be run exactly once in a single log.
        XBoxController.back().and(XBoxController.y()).whileTrue(drivetrain.sysIdDynamic(Direction.kForward));
        XBoxController.back().and(XBoxController.x()).whileTrue(drivetrain.sysIdDynamic(Direction.kReverse));
        XBoxController.start().and(XBoxController.y()).whileTrue(drivetrain.sysIdQuasistatic(Direction.kForward));
        XBoxController.start().and(XBoxController.x()).whileTrue(drivetrain.sysIdQuasistatic(Direction.kReverse));

        // Reset the field-centric heading on left bumper press.
        XBoxController.leftBumper().onTrue(drivetrain.runOnce(drivetrain::seedFieldCentric));

        drivetrain.registerTelemetry(logger::telemeterize);
    }

    public Command getAutonomousCommand() {
        // Simple drive forward auton
        final var idle = new SwerveRequest.Idle();
        return Commands.sequence(
            // Reset our field centric heading to match the robot
            // facing away from our alliance station wall (0 deg).
            drivetrain.runOnce(() -> drivetrain.seedFieldCentric(Rotation2d.kZero)),
            // Then slowly drive forward (away from us) for 5 seconds.
            drivetrain.applyRequest(() ->
                drive.withVelocityX(0.5)
                    .withVelocityY(0)
                    .withRotationalRate(0)
            )
            .withTimeout(5.0),
            // Finally idle for the rest of auton
            drivetrain.applyRequest(() -> idle)
        );
    }
}
